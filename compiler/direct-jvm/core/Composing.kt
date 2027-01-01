package org.jetbrains.kotlin.direct

private const val RUNTIME = "androidx/compose/runtime"

/** Gives all composable functions of the module the parameters that the JVM sees, then rewrites the code of the [resolved] files. */
internal fun compose(module: Module, resolved: Collection<SourceFile>, crew: Crew) {
    val runtime = ComposeRuntime(module.library)
    fun extend(f: FunctionSymbol) { if (f.composable) runtime.full(f).let { f.typedDesc = it.desc(); f.mangled = it.binaryName() } }
    fun extend(p: PropertySymbol) { if (p.composable) runtime.full(runtime.getter(p)) }
    fun extend(c: SourceClass) { c.writtenFunctions.forEach(::extend); c.allDeclaredProperties.forEach(::extend); c.nestedList.forEach(::extend) }
    for (file in module.files) {
        file.functions.forEach(::extend)
        file.properties.forEach(::extend)
        file.classes.forEach(::extend)
        file.localClasses.forEach(::extend)
    }
    crew.map(resolved.toList(), { it.ast.size }) { Composing(runtime, it).run() }
}

/**
 * Makes the composable functions and lambdas of a file ordinary ones, as the
 * Compose plugin does: they get a composer, keep the composition informed of
 * what they call, and do not run again when nothing they use has changed.
 */
internal class Composing(private val runtime: ComposeRuntime, private val file: SourceFile) {
    private val marks = StabilityMarks(file)
    private val captures = Captures()

    /** The values of variables that never get another one, and expressions that always give the same. */
    private val initial = HashMap<Local, Expr>()
    private val fixed = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Expr, Boolean>())
    private val parameters = HashMap<Local, Routine>()

    /** What is rewritten already, which code that is there twice would be again. */
    private val finished = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Any, Boolean>())
    private var keys = 0
    private fun key(): Int = (file.pack + "/" + file.ast.file.substringAfterLast('/') + "#" + keys++).hashCode()

    fun run() {
        file.functions.forEach { function(it, null) }
        for (p in file.properties) {
            accessors(p, null)
            p.initial = p.initial?.let { map(it, Inside(null)) }
            p.delegateField?.let { d -> d.initial = d.initial?.let { map(it, Inside(null)) } }
        }
        file.classes.forEach { members(it, null) }
    }

    private fun once(what: Any) { if (!finished.add(what)) decline("code that is there twice") }

    // ---- declarations ----

    private fun members(c: SourceClass, outer: Spot?) {
        once(c)
        val at = Inside(outer)
        c.superCall?.let { call -> c.superCall = map(call, at) as New }
        for (f in c.constructors) {
            f.frame?.let { if (it !== c.initFrame) plain(it, at) }
            f.delegation?.let { f.delegation = map(it, at) as New }
        }
        c.initFrame?.let { frame ->
            plain(frame, at)
            // The values of the properties are a part of it.
            for (e in (frame.body as? Block)?.body.orEmpty()) if (e is SetField) e.prop.initial = e.value
        }
        for ((_, field) in c.delegates) field.initial = field.initial?.let { map(it, at) }
        for (f in c.writtenFunctions) function(f, at)
        for (p in c.allDeclaredProperties) accessors(p, at)
        for (e in c.entries) e.initial = e.initial?.let { map(it, at) }
        for (n in c.nestedList) members(n, at)
    }

    private fun accessors(p: PropertySymbol, outer: Spot?) {
        p.getterFrame?.let { if (p.composable) composable(runtime.getter(p), it, outer) else plain(it, outer) }
        p.setterFrame?.let { plain(it, outer) }
    }

    private fun function(f: FunctionSymbol, outer: Spot?) {
        val frame = f.frame?.takeIf { it.body != null } ?: return
        if (f.composable) composable(f, frame, outer) else plain(frame, outer)
    }

    /** The code of something that is not composable. */
    private fun plain(frame: Frame, outer: Spot?) {
        once(frame)
        val at = Routine(outer, frame)
        for ((l, d) in frame.defaults.entries) frame.defaults[l] = map(d, at)
        frame.body = frame.body?.let { map(it, at) }
    }

    private fun local(name: String, type: Type, frame: Frame, isVar: Boolean = false) = Local(name, type, isVar).also { it.owner = frame }

    /** The bits [value] at the place for the parameter [slot]. */
    private fun bits(value: Int, slot: Int): Int = value shl (slot % SLOTS * 3 + 1)
    private fun Routine.word(slot: Int): Expr = runtime.get(words[slot / SLOTS])

    /** Adds the bits that [value] gives to what is known about the parameter [slot]. */
    private fun Routine.learn(slot: Int, value: Expr): Expr = words[slot / SLOTS].let { SetLocal(it, runtime.or(runtime.get(it), value)) }
    private fun Routine.forget(slot: Int): Expr = words[slot / SLOTS].let { SetLocal(it, runtime.and(runtime.get(it), bits(7, slot).inv())) }

    /** The start of a function with parameters that are not the same as the last time it ran, and everything else of it that depends on them. */
    private inner class Start(val code: Routine, val given: List<Local>, val contexts: Int, val masks: List<Local>, val defaults: Map<Local, Expr>, val skips: Boolean) {
        private val c = code.composer!!
        private val first = code.inputs.size - given.size

        fun omitted(i: Int): Expr = (i - contexts).let { runtime.isSet(runtime.and(runtime.get(masks[it / MASK]), 1 shl it % MASK)) }

        /** Compares the parameters, whose values are still [passed]. */
        fun compare(passed: List<Local>): List<Expr> {
            if (!skips || !code.compares) return emptyList()
            val out = ArrayList<Expr>()
            val late = ArrayList<Expr>()
            for (slot in 0 until code.inputs.size + if (code.self != null) 1 else 0) {
                if (!code.used[slot]) continue
                val l = code.inputs.getOrNull(slot)
                // Its place among those that can have a default, which the receiver is not.
                val i = if (l == null) -1 else if (code.inputs.size == given.size) slot else if (slot < contexts) slot else slot - first
                val isGiven = l != null && given.getOrNull(i) === l
                val value = if (l == null) code.self!!.let { ThisRef(it, it.self) } else runtime.get(if (isGiven) passed[i] else l)
                val default = if (isGiven) defaults[l] else null
                val element = if (isGiven) l.param?.vararg else null
                if (element != null) {
                    val test = elements(value, element, slot)
                    late.add(if (default != null) If(Not(omitted(i)), test, null, Builtins.unit) else test)
                    continue
                }
                var test = changed(value, marks.of(value.type), slot)
                if (default != null && l in code.varying) test = Logic(true, Not(omitted(i)), test)
                val compare = If(unknown(slot), code.learn(slot, If(test, runtime.int(bits(2, slot)), runtime.int(bits(1, slot)), Builtins.int)), null, Builtins.unit)
                out.add(if (default != null && l !in code.varying) If(omitted(i), code.learn(slot, runtime.int(bits(3, slot))), compare, Builtins.unit) else compare)
            }
            return out + late
        }

        private fun unknown(slot: Int) = runtime.isZero(runtime.and(runtime.get(code.changed[slot / SLOTS]), bits(3, slot)))

        /** Whether a parameter is another one, where the caller may have to say whether its type is stable. */
        private fun changed(value: Expr, s: Stability, slot: Int): Expr {
            if (s.isStable || s.isUnstable) return different(c, value, s, functions = true, instances = true)
            val stable = runtime.isZero(runtime.and(runtime.get(code.changed[slot / SLOTS]), bits(4, slot)))
            return If(stable, different(c, value, Stability.STABLE, functions = true, instances = true), different(c, value, Stability.UNSTABLE, functions = true, instances = true), Builtins.boolean)
        }

        /** Compares the elements of an argument list one by one. */
        private fun elements(array: Expr, element: Type, slot: Int): Expr {
            val type = array.type.classType!!.symbol
            val size = local("\$size", Builtins.int, code.frame)
            val i = local("\$i", Builtins.int, code.frame, isVar = true)
            val e = local("\$element", element, code.frame)
            val view = Subst.of(type.params, array.type.classType!!.args.map { it.type })
            fun learn(test: Expr) = code.learn(slot, If(test, runtime.int(bits(2, slot)), runtime.int(0), Builtins.int))
            val loop = Loop(Compare(LT, runtime.get(i), runtime.get(size)), null, false)
            loop.body = runtime.unit(listOf(runtime.declare(e, runtime.call(type.functions("get").single(), array, runtime.get(i), type = view(type.functions("get").single().result))), learn(changed(runtime.get(e), marks.of(element), slot))))
            loop.step = SetLocal(i, Step(runtime.get(i), 1))
            return runtime.unit(listOf(
                runtime.declare(size, GetProp(type.properties("size").single(), array, null, Builtins.int)),
                runtime.startMovable(c, key(), runtime.get(size)),
                learn(different(c, runtime.get(size), Stability.STABLE, functions = true, instances = true)),
                runtime.declare(i, runtime.int(0)), loop,
                runtime.endMovable(c),
                If(runtime.isZero(runtime.and(code.word(slot), bits(7, slot))), code.learn(slot, runtime.int(bits(1, slot))), null, Builtins.unit),
            ))
        }

        /** Gives the parameters their defaults. A default that varies is not computed again when the function runs again. */
        fun settle(): List<Expr> {
            val held = given.indices.filter { given[it] in defaults }
            fun slot(i: Int) = code.inputs.indexOf(given[i])
            fun all(compute: Boolean): List<Expr> = held.mapNotNull { i ->
                val l = given[i]
                val out = ArrayList<Expr>(2)
                if (compute) out.add(SetLocal(l, defaults.getValue(l)))
                if (skips && code.compares && l in code.varying) out.add(code.forget(slot(i)))
                if (out.isEmpty()) null else If(omitted(i), runtime.unit(out), null, Builtins.unit)
            }
            if (!skips || code.varying.isEmpty()) return all(compute = true)
            val runs = Logic(false, runtime.isZero(runtime.and(runtime.get(code.changed[0]), 1)), runtime.defaultsInvalid(c))
            return listOf(
                runtime.startDefaults(c),
                If(runs, runtime.unit(all(compute = true)), runtime.unit(listOf(runtime.skipToGroupEnd(c)) + all(compute = false)), Builtins.unit),
                runtime.endDefaults(c),
            )
        }

        /** Runs the [body] unless nothing that it uses has changed. */
        fun run(body: List<Expr>): Expr {
            if (!skips) return runtime.unit(body)
            val tests = code.words.mapIndexed { w, word ->
                var mask = 0
                for (slot in w * SLOTS until minOf(w * SLOTS + SLOTS, code.used.size)) if (code.used[slot]) mask = mask or bits(1, slot)
                when {
                    code.used.isEmpty() -> runtime.isSet(runtime.get(word))
                    mask == 0 -> runtime.isSet(runtime.and(runtime.get(word), 1))
                    else -> runtime.isEqual(runtime.and(runtime.get(word), mask or 1), mask, not = true)
                }
            }
            return If(runtime.runs(c, tests.reduce { a, b -> Logic(false, a, b) }, code.words[0]), runtime.unit(body), runtime.unit(listOf(runtime.skipToGroupEnd(c))), Builtins.unit)
        }
    }

    private fun composable(f: FunctionSymbol, frame: Frame, outer: Spot?) {
        once(frame)
        val annotated = f.composition!!
        val full = runtime.full(f)
        full.frame = frame
        if (f.isSuspend) decline("composable suspend function")
        val given = frame.params
        val unit = isUnit(settled(f.result))
        val restarts = unit && !frame.isLocalFunction && !isLocal(f.owner) && !f.isInline && annotated.restarts && !annotated.explicit && !annotated.reads && (f.modality == Modality.FINAL || f.closed)
        // A default takes the place of what the caller passes, also when the function runs again.
        // K2 looks for the place of a default in the parameter itself when it copies the code of an inline function.
        val passed = given.map { l -> if (l in frame.defaults && !f.isInline) local(l.name, l.type, frame) else l }
        val composer = local("\$composer", runtime.givenComposer, frame)
        val changed = List(changeWords(slots(f, annotated.given))) { local(runtime.numbered("\$changed", it), Builtins.int, frame) }
        val masks = full.params.drop(given.size + 1 + changed.size).map { local(it.name, Builtins.int, frame) }
        val code = Routine(outer, frame, own = if (restarts) local("\$composer", runtime.givenComposer, frame) else composer, composition = annotated)
        val c = code.composer!!
        code.changed = changed
        code.inputs = frame.inputs
        code.self = f.owner.takeIf { !f.isStatic && !frame.isLocalFunction }
        code.used = BooleanArray(slots(f, annotated.given))
        if (code.used.size != code.inputs.size + if (code.self != null) 1 else 0) decline("parameters of a composable function")
        val skips = restarts && annotated.skips
        code.words = if (skips && code.used.isNotEmpty()) changed.mapIndexed { i, _ -> local(runtime.numbered("\$dirty", i), Builtins.int, frame, isVar = true) } else changed
        for (l in code.inputs) parameters[l] = code
        code.groupRequired = !restarts && (f.modality != Modality.FINAL || f.isOverride)

        val before = Span(code, live = true)
        val defaults = LinkedHashMap<Local, Expr>()
        for ((l, d) in frame.defaults) defaults[l] = default(f, l.param, d, before).also { if (!isFixed(it)) code.varying.add(l) }
        before.needAll()
        before.settle()
        if (annotated.forwards) forwarded = frame.body.let { if (it is Return) it.value else (it as Block).body.single() }
        val (body, result) = split(frame.body!!, frame) { map(it, code) }
        frame.defaults.clear()
        frame.params = passed + composer + changed + masks

        val start = Start(code, given, f.contexts, masks, defaults, skips)
        val out = ArrayList<Expr>()
        val own = given.indices.filter { passed[it] !== given[it] }.map { runtime.declare(given[it], runtime.get(passed[it])) }
        if (restarts) {
            fun end() = runtime.endRestart(c, frame, again(f, full, frame, given, changed, masks))
            code.close(::end)
            out.add(runtime.declare(c, runtime.startRestart(composer, key())))
            code.marker?.let { out.add(runtime.declare(it, runtime.marker(c))) }
            if (code.compares) for ((i, w) in code.words.withIndex()) out.add(runtime.declare(w, runtime.get(changed[i])))
            out.addAll(start.compare(passed))
            out.addAll(own)
            out.add(start.run(start.settle() + body))
            out.add(end())
        } else {
            if (code.returnsEarly && !annotated.reads && !annotated.explicit) code.groupRequired = true
            if (code.groupRequired) { code.close { runtime.endReplace(c) }; out.add(runtime.startReplace(c, key())) } else { code.needAll(); code.settle() }
            code.marker?.let { out.add(runtime.declare(it, runtime.marker(c))) }
            out.addAll(own)
            out.addAll(start.settle())
            out.addAll(body)
            if (code.groupRequired && !ends(body)) out.add(runtime.endReplace(c))
        }
        frame.body = whole(out, result, frame)
    }

    private fun default(f: FunctionSymbol, p: Param?, value: Expr, at: Spot): Expr {
        val x = value.real
        return if (p != null && inlines(f, p) && x is LambdaExpr && x.sam == null) expand(x, p, Arguments(at, composable = true, catches = false)) else map(value, at)
    }

    private fun isLocal(c: ClassSymbol?): Boolean = (c as? SourceClass)?.isLocal == true

    /** Whether the last of the statements leaves the code, so that nothing after it runs. */
    private fun ends(all: List<Expr>): Boolean = all.lastOrNull()?.let { isNothing(it.type) } == true

    private fun isNothing(t: Type): Boolean = settled(t).let { it.isClass("kotlin/Nothing") && !it.nullable }

    /** The code behind a mark that nothing needs its value, if it never comes to an end. */
    private val Expr.bare: Expr get() = real.let { if (it is Discard && isNothing(it.value.type)) it.value.bare else it }

    private fun whole(all: List<Expr>, result: Expr?, frame: Frame): Expr = when {
        result == null -> Block(all, if (ends(all)) Builtins.nothing else Builtins.unit)
        else -> Block(all + Return(frame, result), Builtins.nothing)
    }

    /**
     * The statements of a body, as [rewrite] makes them, without the value that
     * comes last. That is in a variable then, so that groups can end before the
     * code gives it.
     */
    private fun split(body: Expr, frame: Frame, rewrite: (Expr) -> Expr): Pair<List<Expr>, Expr?> {
        val out = ArrayList<Expr>()
        var x = body.bare
        while (x is Block && x.body.isNotEmpty()) {
            for (i in 0 until x.body.size - 1) out.add(statement(rewrite(x.body[i])))
            x = x.body.last().bare
        }
        if (x is Return && x.target === frame) x = x.value?.real ?: return out to null
        val value = rewrite(x)
        val wanted = frame.result?.let(::settled)
        if (isNothing(value.type) || isUnit(settled(value.type)) || wanted != null && isUnit(wanted)) { out.add(statement(value)); return out to null }
        val kept = local("\$result", valueType(value, wanted), frame)
        out.add(runtime.declare(kept, value))
        return out to runtime.get(kept)
    }

    private fun statement(e: Expr): Expr = if (isUnit(settled(e.type)) || isNothing(e.type)) e else Discard(e).also { it.line = e.line }

    /** The type of a variable for a value, which for a number without one is that [wanted]. */
    private fun valueType(e: Expr, wanted: Type?): Type = settled(e.type).let { t -> if (t is LitType) wanted?.takeIf { it !is LitType } ?: (wanted as? LitType ?: t).default() else t }

    private fun typeOf(e: Expr): Type = valueType(e, null)

    /** Runs the function again with what it got. */
    private fun again(f: FunctionSymbol, full: FunctionSymbol, frame: Frame, given: List<Local>, changed: List<Local>, masks: List<Local>): Expr {
        val inner = Frame(frame, frame.owner, frame.name)
        inner.isLambda = true
        inner.result = Builtins.unit
        val next = local("\$next", runtime.givenComposer, inner)
        inner.params = listOf(next, local("\$force", Builtins.int, inner))
        val words = changed.mapIndexed { i, w -> runtime.updated(if (i == 0) runtime.or(runtime.get(w), runtime.int(1)) else runtime.get(w)) }
        val args: List<Expr> = given.map(runtime::get) + runtime.on(next) + words + masks.map(runtime::get)
        val on = f.owner?.takeIf { !f.isStatic }?.let { ThisRef(it, it.self) }
        inner.body = runtime.unit(listOf(Call(full, on, frame.receiver?.let(runtime::get), args.toTypedArray(), Builtins.unit, f.typeParams.map { it.type }).also { it.paramTypes = full.params.map { p -> p.type } }))
        return LambdaExpr(inner, runtime.functionType(inner.params.map { it.type }, Builtins.unit))
    }

    // ---- what is known about values ----

    /** What is known about an argument: whether it is always the same, or the parameter [slot] of [code]. */
    private class Known(val stability: Stability, val fixed: Boolean, val code: Routine?, val slot: Int)

    private fun known(e: Expr, at: Spot, element: Type? = null): Known {
        val x = e.real
        if (isFixed(x)) return Known(Stability.STABLE, true, null, 0)
        if (element != null) return Known(marks.of(element), false, null, 0)
        if (x is Cast) return known(x.value, at).let { Known(marks.of(typeOf(x)), it.fixed, it.code, it.slot) }
        if (x is GetLocal) {
            parameters[x.local]?.let { c -> if (reaches(at, c)) return Known(marks.of(typeOf(x)), false, c, c.inputs.indexOf(x.local)) }
            initial[x.local]?.let { return known(it, at) }
        }
        return Known(marks.of(typeOf(x)), false, null, 0)
    }

    /** Whether the code at [at] runs as part of [code]. */
    private fun reaches(at: Spot, code: Routine): Boolean {
        var p: Spot? = at
        while (p != null) {
            if (p === code) return true
            if (p is Inside || p is Routine && !p.passes) return false
            p = p.outer
        }
        return false
    }

    /** Whether the value is the same each time. Nothing is wrong if it is and this does not see it. */
    private fun isFixed(e: Expr): Boolean = when (val x = e.real) {
        is Const, is ObjectRef -> true
        is GetLocal -> initial[x.local]?.let(::isFixed) == true
        is Cast -> isFixed(x.value)
        is GetProp -> x.prop.isConst || x.prop.enumEntry != null
        else -> x in fixed
    }

    /** The code that says whether a value is stable, null if only the value can. */
    private fun stableBits(s: Stability, at: Spot): Expr? = when (s) {
        is Stability.Known -> if (s.stable) runtime.int(0) else null
        is Stability.Marked -> runtime.mark(s.of)
        is Stability.All -> s.parts.map { stableBits(it, at) ?: return null }.reduceOrNull { a, b -> runtime.or(a, b) } ?: runtime.int(0)
        is Stability.Argument -> argumentBits(s.of, at)
        Stability.Open -> null
    }

    /** What the caller of the function around the code said about the type that it gives for [p]. */
    private fun argumentBits(p: TypeParam, at: Spot): Expr? {
        var x: Spot? = at
        while (x != null && x !is Inside) {
            if (x is Routine && x.own != null) {
                val slot = x.inputs.indexOfFirst { l -> settled(l.type).let { it is ParamType && it.param === p } }
                if (slot >= 0) return runtime.and(runtime.move(runtime.get(x.changed[slot / SLOTS]), slot, 0), UNSTABLE)
            }
            x = x.outer
        }
        return null
    }

    /** The words that tell the callee about its [args]. */
    private fun words(args: List<Known?>, at: Spot): List<Expr> = List(changeWords(args.size)) { w ->
        var constant = 0
        var all: Expr? = null
        fun add(e: Expr) { all = all?.let { runtime.or(it, e) } ?: e }
        for (slot in w * SLOTS until minOf(w * SLOTS + SLOTS, args.size)) {
            val k = args[slot] ?: continue
            if (!k.stability.isStable) stableBits(k.stability, at)?.let { if (!(it is Const && it.value == 0)) add(runtime.move(it, 0, slot)) }
            if (k.fixed) constant = constant or bits(3, slot)
            else if (k.code != null) add(runtime.and(runtime.move(k.code.word(k.slot), k.slot, slot), bits(7, slot)))
        }
        val known = all
        if (known == null) runtime.int(constant) else if (constant == 0) known else runtime.or(runtime.int(constant), known)
    }

    /** Asks the composer whether [value] is another one than last time. */
    private fun different(c: Local, value: Expr, s: Stability, functions: Boolean, instances: Boolean): Expr {
        val t = typeOf(value)
        val k = t.classType
        if (k != null && !t.nullable && k.symbol.value) return different(c, underlying(value, k), marks.of(underlying(value, k).type), functions, instances)
        val isFunction = k?.symbol is FunctionClass
        return runtime.changed(c, value, same = if (isFunction) functions else instances && !s.isStable)
    }

    private fun underlying(value: Expr, t: ClassType): Expr {
        val c = t.symbol
        val p = PropertySymbol(c.underlyingName!!)
        p.owner = c
        p.type = c.underlying!!
        return GetProp(p, value, null, Subst.of(c.params, t.args.map { if (it.variance == Variance.STAR) Builtins.anyOrNull else it.type })(c.underlying!!))
    }

    /** Whether something that is kept because of [value] has to be made anew. Null if that is never so. */
    private fun invalid(value: Expr, k: Known, at: Spot, instances: Boolean): Expr? {
        if (k.fixed) return null
        val changed = { different(at.composer!!, value, k.stability, functions = false, instances) }
        val code = k.code
        if (code == null || k.stability.isUnstable || !runtime.keepsFlags) return changed()
        val word = { code.word(k.slot) }
        if (code.compares && value.real.let { it !is GetLocal || it.local !in code.varying } && code.inputs[k.slot] !in code.varying) {
            val differs = runtime.isEqual(runtime.and(word(), bits(7, k.slot)), bits(2, k.slot))
            return if (k.stability.isStable) differs else Logic(false, differs, Logic(true, runtime.isSet(runtime.and(word(), bits(4, k.slot))), changed()))
        }
        val unclear = Compare(GT, runtime.xor(runtime.and(word(), bits(7, k.slot)), bits(3, k.slot)), runtime.int(bits(2, k.slot)))
        return Logic(false, Logic(true, unclear, changed()), runtime.isEqual(runtime.and(word(), bits(3, k.slot)), bits(2, k.slot)))
    }

    private fun invalid(values: List<Expr>, at: Spot, instances: Boolean): Pair<Expr?, Boolean> {
        val known = values.map { known(it, at) }
        return values.zip(known).mapNotNull { (v, k) -> invalid(v, k, at, instances) }.reduceOrNull(runtime::either) to known.all { it.fixed }
    }

    // ---- groups ----

    /** The code with a group of its own, in a place where it may run or not, or more than once. */
    private fun grouped(e: Expr, span: Span, at: Spot, value: Boolean, wanted: Type?): Expr {
        val c = at.composer!!
        val start = runtime.startReplace(c, key())
        if (!span.composes && !span.leaves) return Block(listOf(start, runtime.endReplace(c), if (value) e else statement(e)), if (value) e.type else Builtins.unit)
        span.close { runtime.endReplace(c) }
        return Block(around(start, e, { runtime.endReplace(c) }, value, wanted, at), if (value || isNothing(e.type)) e.type else Builtins.unit)
    }

    private fun around(start: Expr, e: Expr, end: () -> Expr, value: Boolean, wanted: Type?, at: Spot): List<Expr> = when {
        isNothing(e.type) -> listOf(start, e)
        !value || isUnit(settled(e.type)) -> listOf(start, statement(e), end())
        else -> local("\$group", valueType(e, wanted), at.code!!.frame).let { listOf(start, runtime.declare(it, e), end(), runtime.get(it)) }
    }

    /** The code with a group of its own if something else beside it composes too. */
    private fun gap(e: Expr, span: Span, at: Spot, value: Boolean): Expr {
        val c = at.composer!!
        val body = arrayListOf(e)
        Span.add(Gap(span, { runtime.endReplace(c) }) {
            val all = around(runtime.startReplace(c, key()), e, { runtime.endReplace(c) }, value, null, at)
            body.clear()
            body.addAll(all)
        }, at)
        return Block(body, e.type)
    }

    // ---- expressions ----

    private fun map(e0: Expr, at: Spot): Expr {
        val e = e0.real
        return when (e) {
            is GetLocal -> e.also { use(it.local, at) }
            is ThisRef -> e.also { use(it.owner, at) }
            is SuperRef -> e.also { use(it.owner, at) }
            is SetLocal -> e.mapped { map(it, at) }.also { s -> if (e.declares && !e.local.isVar && !e.local.uninitialized) initial[e.local] = (s as SetLocal).value }
            is Call -> call(e, at)
            is New -> new(e, at)
            is LambdaExpr -> lambda(e, at)
            is FunctionRef -> reference(e, at)
            is PropertyRef -> if (e.prop.composable) decline("reference to a composable property") else e.mapped { map(it, at) }
            is GetProp -> if (e.prop.composable) getter(e, at) else e.mapped { map(it, at) }
            is If -> if (at.live && at.code?.composition?.explicit != true) branches(e, at) else e.mapped { map(it, at) }
            is Logic -> if (at.live && at.code?.composition?.explicit != true) logic(e, at) else e.mapped { map(it, at) }
            is Loop -> if (at.live) loop(e, at) else e.mapped { map(it, at) }
            is Jump -> jump(e, at)
            is Return -> leave(e, at)
            is Discard -> if (isNothing(e.value.type)) map(e.value, at) else e.mapped { map(it, at) }
            is Try -> {
                val inside = Attempt(at, true)
                val after = Attempt(at, false)
                Try(map(e.body, inside), e.catches.map { Catch(it.local, map(it.body, after)) }, e.finally?.let { map(it, after) }, e.type).also { it.line = e.line; it.asked = e.asked }
            }
            is DeclareClass -> e.also { members(it.symbol, at) }
            is DeclareFunction -> e.also { function(it.fn, at) }
            else -> e.mapped { map(it, at) }
        }
    }

    private fun use(l: Local, at: Spot) {
        parameters[l]?.let { it.used[it.inputs.indexOf(l)] = true }
        // A lambda that must not compose could do so through a parameter that does not say the same.
        if (l.param?.silent == false && settled(l.type).classType?.symbol is FunctionClass && (l.inlineable || (l.owner as? Frame)?.symbol?.isInline == true) &&
            generateSequence(at) { it.outer }.takeWhile { it !is Inside && !(it is Routine && (!it.inlined || it.crosses)) }.any { it is Routine && it.silent }) decline("lambda that may compose where nothing can")
    }

    private fun use(c: ClassSymbol, at: Spot) {
        var p: Spot? = at
        while (p != null) {
            if (p is Routine) p.self?.let { self -> if (generateSequence(self) { it.outer }.any { it === c }) p.used[p.used.size - 1] = true }
            p = p.outer
        }
    }

    private fun branches(e: If, at: Spot): Expr {
        class Branch(val source: If, val condition: Expr, val test: Span, val then: Expr, val result: Span)
        val whole = Span(at, live = true)
        val all = ArrayList<Branch>()
        var x = e
        while (true) {
            val test = Span(whole, live = true)
            val condition = map(x.condition, test)
            val result = Span(whole, live = true)
            all.add(Branch(x, condition, test, map(x.then, result), result))
            x = x.otherwise?.real as? If ?: break
        }
        val last = Span(whole, live = true)
        val other = x.otherwise?.let { map(it, last) }
        val composes = last.composes || all.any { it.result.composes }
        val wraps = all.drop(1).any { it.test.composes }
        fun value(of: If) = of.otherwise != null && !isUnit(settled(of.type))
        var rest: Expr? = if (composes) grouped(other ?: runtime.unit(emptyList()), last, at, value(x), e.type) else other
        for (b in all.asReversed()) {
            if (b.test.composes) { b.test.needAll(); b.test.settle() }
            rest = b.source.with(b.condition, if (composes) grouped(b.then, b.result, at, value(b.source), e.type) else b.then, rest)
        }
        return if (wraps) gap(rest!!, whole, at, value(e)) else rest!!
    }

    private fun logic(e: Logic, at: Spot): Expr {
        val whole = Span(at, live = true)
        val left = Span(whole, live = true)
        val a = map(e.left, left)
        val right = Span(whole, live = true)
        val b = map(e.right, right)
        if (left.composes) { left.needAll(); left.settle() }
        if (!right.composes) return if (a === e.left && b === e.right) e else Logic(e.and, a, b).also { it.line = e.line }
        // What follows finds the same groups whether the right side runs or not.
        val runs = grouped(b, right, at, value = true, Builtins.boolean)
        val skips = grouped(Const(!e.and, Builtins.boolean), Span(whole, live = true), at, value = true, Builtins.boolean)
        return (if (e.and) If(a, runs, skips, Builtins.boolean) else If(a, skips, runs, Builtins.boolean)).also { it.line = e.line }
    }

    private fun loop(e: Loop, at: Spot): Expr {
        val span = Turns(at, e)
        e.test = e.test?.let { map(it, span) }
        if (span.separate) decline("condition that starts the next turn")
        e.body = map(e.body, span)
        // It runs after the group for the turn.
        e.step = e.step?.let { map(it, at) }
        if (span.separate && span.composes) e.body = grouped(e.body, span, at, value = false, null).let { b ->
            // The condition after the body can use its variables.
            if (e.postTest && b is Block) Block(b.body.flatMap { s -> if (s is Block && isUnit(settled(s.type))) s.body else listOf(s) }, b.type) else b
        }
        val code = at.code!!
        if (!span.composes || span.separate && (code.groupRequired || code.returnsEarly)) return e
        span.needAll()
        return gap(e, span, at, value = false)
    }

    private fun jump(e: Jump, at: Spot): Expr {
        val exit = ArrayList<Expr>()
        var p: Spot? = at
        val passed = ArrayList<Span>()
        while (p != null && p !is Inside) {
            if (p is Span) {
                // Loops that compose nothing have no place.
                if (p is Turns && p.loop === e.loop) {
                    if (passed.any { it is Routine && !it.passes }) decline("jump out of code that composes nothing")
                    for (s in passed) if (s is Turns) s.jump(e, exit) else s.leave(exit)
                    p.jump(e, exit)
                    return Block(listOf(runtime.unit(exit), e), Builtins.nothing)
                }
                passed.add(p)
                if (p is Routine && !p.inlined) break
            }
            p = p.outer
        }
        return e
    }

    private fun leave(e: Return, at: Spot): Expr {
        if (!at.live) {
            var p: Spot? = at
            while (p != null && p !is Inside) {
                if (p is Routine && p.frame === e.target) { if (p.live) decline("return out of code that composes nothing"); break }
                p = p.outer
            }
            return e.mapped { map(it, at) }
        }
        val inside = Span(at, live = true, transparent = true)
        val v = e.value?.let { map(it, inside) }
        if (v != null && isNothing(v.type)) return v
        val exit = ArrayList<Expr>()
        leave(e.target, at, exit)
        val wanted = e.target.result?.let(::settled)
        fun back(value: Expr?) = Return(e.target, value).also { it.line = e.line }
        if (v == null) return Block(listOf(runtime.unit(exit), back(null)), Builtins.nothing)
        if (isUnit(settled(v.type)) && (wanted == null || isUnit(wanted))) return Block(listOf(statement(v), runtime.unit(exit), back(null)), Builtins.nothing)
        val kept = local("\$return", valueType(v, wanted), at.code!!.frame)
        return Block(listOf(runtime.declare(kept, v), runtime.unit(exit), back(runtime.get(kept))), Builtins.nothing)
    }

    /** Notes the [exit] in all code between [at] and the end of [target]. */
    private fun leave(target: Frame, at: Spot, exit: MutableList<Expr>) {
        val passed = ArrayList<Span>()
        var leaving = false
        var p: Spot = at
        while (true) {
            if (p is Routine) {
                val composed = (p.outer as? Arguments)?.composable == true
                if (p.frame === target) {
                    p.returnsEarly = true
                    if (!leaving || !runtime.hasMarkers) {
                        for (s in passed) s.leave(exit)
                        p.leave(exit)
                        if (p.inlined && composed) p.breaksOut = true
                        return
                    }
                    if (p.own == null) decline("return through a composable function into a lambda")
                    val code = p
                    val marker = code.marker ?: local("\$marker", Builtins.int, code.frame).also { code.marker = it }
                    exit.add(runtime.endToMarker(at.composer!!, marker))
                    if (p.inlined) p.breaksOut = true else p.leave(exit)
                    return
                }
                if (!p.inlined) decline("return out of a composable lambda")
                passed.add(p)
                if (composed) { p.breaksOut = true; leaving = true }
            } else if (p is Span) passed.add(p)
            p = p.outer ?: decline("target of a return")
        }
    }

    // ---- calls ----

    private fun inlines(f: FunctionSymbol, p: Param): Boolean = (f.isInline || f.isConstructor && isArray(f.owner!!)) && !p.noinline && !p.type.nullable && p.type.classType?.symbol is FunctionClass

    private fun new(e: New, at: Spot): Expr {
        val c = e.ctor.owner as? SourceClass
        val result = if (isArray(e.ctor.owner!!)) expanded(at, e.ctor, e.ctor.params, e.type) { inside, lambdas -> e.mapped { argument(it, e.args, e.ctor, e.ctor.params, inside, lambdas) } } else e.mapped { map(it, at) }
        if (c != null && c.anonymous) members(c, at)
        return result
    }

    private fun call(e: Call, at: Spot): Expr {
        val f = e.fn
        if (f.composable) return composed(e, at)
        if (!f.isInline) return e.mapped { map(it, at) }
        return expanded(at, f, f.params, e.type) { inside, lambdas -> e.mapped { argument(it, e.args, f, f.params, inside, lambdas) } }
    }

    /** A call of an inline function that is not composable, whose lambdas can compose all the same. */
    private fun expanded(at: Spot, f: FunctionSymbol, params: List<Param>, type: Type, rewrite: (Spot, Lambdas) -> Expr): Expr {
        val inside = Arguments(at, composable = false, catches = f.name == "runCatching" && f.pack == "kotlin")
        val lambdas = Lambdas(inside, grouped = params.count { inlines(f, it) } > 1)
        val result = rewrite(inside, lambdas)
        if (!lambdas.captures) return result
        lambdas.needAll()
        return gap(result, lambdas, at, value = !isUnit(settled(type)))
    }

    private fun argument(a: Expr, args: Array<Expr?>, f: FunctionSymbol, params: List<Param>, inside: Spot, lambdas: Spot): Expr {
        val i = args.indexOfFirst { it === a }
        val p = if (i < 0) null else params[i]
        if (p == null || !inlines(f, p)) return map(a, inside)
        val x = a.real
        if (x !is LambdaExpr || x.sam != null) return map(a, lambdas)
        return expand(x, p, lambdas)
    }

    /** A lambda whose code takes the place of its call in an inline function. */
    private fun expand(a: LambdaExpr, p: Param, at: Spot): Expr {
        val frame = a.frame
        once(frame)
        if (frame.composable) return expandComposable(a, p, at)
        val code = Routine(at, frame, inlined = true, keeps = !p.crossinline && !p.silent && !frame.isAnonymousFunction, silent = p.silent, crosses = p.crossinline)
        if (!code.live || (at as? Lambdas)?.grouped != true) {
            frame.body = frame.body?.let { map(it, code) }
            if (code.groups) Span.capture(code)
            return a
        }
        val source = frame.body ?: return a
        val (body, result) = split(source, frame) { map(it, code) }
        if (!code.groups) { frame.body = whole(body, result, frame); return a }
        Span.capture(code)
        val c = code.composer!!
        code.close { runtime.endReplace(c) }
        frame.body = whole(listOf(runtime.startReplace(c, key())) + body + if (ends(body)) emptyList() else listOf(runtime.endReplace(c)), result, frame)
        return a
    }

    private fun expandComposable(a: LambdaExpr, p: Param, at: Spot): Expr {
        // Another lambda that composes can run the code.
        if ((at as? Arguments)?.composable != true && !p.crossinline) decline("composable lambda for an inline function that is not composable")
        val frame = a.frame
        val code = lambdaCode(a, at, inlined = true, p)
        val c = code.composer!!
        val (body, result) = split(frame.body!!, frame) { map(it, code) }
        code.needAll()
        val out = ArrayList<Expr>()
        code.marker?.let { out.add(runtime.declare(it, runtime.marker(c))) }
        if (code.breaksOut || p.crossinline || !isUnit(settled(frame.result!!))) {
            code.close { runtime.endReplace(c) }
            out.add(runtime.startReplace(c, key()))
            out.addAll(body)
            if (!ends(body)) out.add(runtime.endReplace(c))
        } else { code.settle(); out.addAll(body) }
        frame.body = whole(out, result, frame)
        retype(a)
        return a
    }

    /** Gives a composable lambda its composer, and words for what is known about its parameters and itself. */
    private fun lambdaCode(a: LambdaExpr, at: Spot, inlined: Boolean, p: Param?): Routine {
        val frame = a.frame
        val inputs = frame.inputs
        // The plugin of K2 counts one word less here than it then expects, and crashes.
        if (!inlined && inputs.isNotEmpty() && inputs.size % SLOTS == 0) decline("composable lambda with ${inputs.size} parameters")
        val composer = local("\$composer", runtime.givenComposer, frame)
        val changed = List(changeWords(inputs.size + 1)) { local(runtime.numbered("\$changed", it), Builtins.int, frame) }
        frame.params = inputs + composer + changed
        frame.receiver = null
        frame.contexts = 0
        val code = Routine(at, frame, own = composer, inlined = inlined, keeps = inlined && !p!!.crossinline && !p.silent, silent = p?.silent == true, crosses = p?.crossinline == true, composition = Composition())
        code.inputs = inputs
        code.used = BooleanArray(inputs.size + 1).also { it[inputs.size] = true }
        code.changed = changed
        code.words = changed
        for (l in inputs) parameters[l] = code
        return code
    }

    private fun retype(a: LambdaExpr) { a.type = runtime.functionType(a.frame.inputs.map { it.type }, a.frame.result!!) }

    /** Refuses what K2 reports at a composable call. */
    private fun allow(reads: Boolean, at: Spot) {
        if (!at.live) decline("composable call outside of a composable function")
        var p: Spot? = at
        while (p != null) {
            if (p is Attempt && p.body) decline("composable call in a try")
            if (p is Arguments && p.catches) decline("composable call in runCatching")
            if (p is Routine && p.own != null) { if (p.composition?.reads == true && !reads) decline("composable call in code that only reads"); return }
            p = p.outer
        }
    }

    private fun isRuntime(f: FunctionSymbol, name: String): Boolean = f.name == name && f.pack == RUNTIME && f.owner == null

    /** The function that declares the defaults of a composable one that others can override, which may be the one. */
    private fun declaring(f: FunctionSymbol): FunctionSymbol? = when {
        f.owner == null || f.owner is FunctionClass || f.visibility == Visibility.LOCAL -> null
        f.defaultsApart -> f
        f.isOverride || f.origin != Origin.SOURCE -> f.params.indices.firstNotNullOfOrNull { f.defaultSource(it) }?.symbol?.let { if (it.defaultsApart) it else decline("inherited defaults of a composable function") }
        else -> null
    }

    /** The call of the function that gives [root], the one of a call, its defaults. */
    private fun defaulted(e: Call, root: FunctionSymbol, at: Spot): Expr {
        if (root.origin == Origin.SOURCE) return composed(e.with(defaultsOf(root), e.dispatch, e.receiver, e.args), at)
        if (root.origin != Origin.KOTLIN) decline("default of a foreign function")
        val to = runtime.libraryDefaults(root)
        if (!to.isStatic) return composed(e.with(to, e.dispatch, e.receiver, e.args), at)
        // The instance comes first all the same.
        val first = Local("\$on", root.owner!!.plain(false), false)
        first.owner = at.code!!.frame
        val simple = e.dispatch!!.real.let { it is GetLocal && !it.local.isVar || it is ThisRef || it is ObjectRef }
        if (root.contexts > 0 || e.receiver != null && !simple) decline("receiver of a composable function with defaults")
        val on = if (simple) e.dispatch else runtime.get(first)
        val args = arrayOf(*e.args, on, *listOfNotNull(e.receiver).toTypedArray())
        val call = Call(to, null, null, args, e.type, root.owner!!.params.map { Builtins.anyOrNull } + e.typeArgs).also {
            it.line = e.line
            it.paramTypes = root.params.indices.map { i -> e.paramTypes.getOrNull(i) ?: root.params[i].type } + on.type + listOfNotNull(e.receiver?.let { r -> e.receiverType ?: r.type })
            it.order = e.order?.takeIf { o -> o.isNotEmpty() }?.let { o -> if (e.receiver == null) o + root.params.size else intArrayOf(root.params.size + 1, *o, root.params.size) }
        }
        if (simple) return composed(call, at)
        val value = map(e.dispatch, at)
        first.type = typeOf(value)
        initial[first] = value
        return Block(listOf(runtime.declare(first, value), composed(call, at)), e.type)
    }

    /** The call that the code being written consists of, if that only gives a function its defaults. */
    private var forwarded: Expr? = null

    private fun composed(e: Call, at: Spot): Expr {
        val f = e.fn
        if (!e.viaSuper && e !== forwarded) declaring(f)?.let { return defaulted(e, it, at) }
        val reads = f.composition!!.reads
        allow(reads, at)
        val full = runtime.full(f)
        val given = f.composition!!.given
        if (isRuntime(f, "remember")) remember(e, given, at)?.let { return it }
        if (isRuntime(f, "key")) return keyed(e, at)
        if (f.origin == Origin.SOURCE && f.isOperator && (f.name == "getValue" || f.name == "setValue" || f.name == "provideDelegate")) decline("composable delegate")
        for (i in given.indices) if (e.args[i] == null && !given[i].default && given[i].vararg == null) decline("argument of a composable call")
        val inside = Arguments(at, composable = true, catches = false)
        val on = e.dispatch?.let { map(it, inside) }
        val to = e.receiver?.let { map(it, inside) }
        val args = arrayOfNulls<Expr>(given.size)
        for (i in e.order?.takeIf { it.size == given.size } ?: given.indices.toList().toIntArray()) args[i] = e.args[i]?.let { a -> argument(a, e.args, f, given, inside, inside) }
        Span.composes(at, grouped = !reads)
        val c = at.composer!!
        val known = placed(f.contexts, to?.let { known(it, at) }, given.indices.map { i -> args[i]?.let { known(it, at, given[i].vararg) } }) +
            if (f.owner == null || f.isStatic) emptyList() else listOf(on?.let { known(it, at) })
        val more = arrayListOf(runtime.on(c))
        more.addAll(words(known, at))
        more.addAll(masks(f, given) { args[it] == null })
        return e.with(full, on, to, args, more)
    }

    /** The words that say which parameters of a function take their default. */
    private fun masks(f: FunctionSymbol, given: List<Param>, omitted: (Int) -> Boolean): List<Expr> {
        if (f.owner is FunctionClass || f.defaultsApart || given.none { it.default }) return emptyList()
        return List((given.size - f.contexts + MASK - 1) / MASK) { w ->
            var mask = 0
            for (i in w * MASK until minOf(given.size - f.contexts, w * MASK + MASK)) if (omitted(i + f.contexts) && given[i + f.contexts].default) mask = mask or (1 shl i % MASK)
            runtime.int(mask)
        }
    }

    private fun getter(e: GetProp, at: Spot): Expr {
        val p = e.prop
        if (p.name == "currentComposer" && p.pack == RUNTIME) {
            allow(true, at)
            Span.composes(at, grouped = false)
            return runtime.on(at.composer!!)
        }
        return composed(Call(runtime.getter(p), e.dispatch, e.receiver, e.contexts.toTypedArray(), e.type, emptyList(), e.viaSuper).also { it.line = e.line; it.owner = e.owner }, at)
    }

    /** `remember`, whose code runs right here. Null if its keys come in an array. */
    private fun remember(e: Call, given: List<Param>, at: Spot): Expr? {
        val keys = ArrayList<Expr>()
        for (i in 0 until given.size - 1) {
            val a = e.args[i]?.real ?: continue
            if (given[i].vararg == null) keys.add(a) else if (a is ArrayOf && a.spread.none { it }) keys.addAll(a.items) else return null
        }
        val values = keys.map { map(it, at) }
        Span.composes(at, grouped = true)
        val before = ArrayList<Expr>()
        val shown = values.map { v ->
            // A key that is the same each time is not compared, but its code runs.
            if (v.real.let { it is GetLocal || it is Const || it is HeldOnce || it is LambdaExpr || it is FunctionRef } || known(v, at).code != null) v
            else { val l = local("\$key", typeOf(v), at.code!!.frame); before.add(runtime.declare(l, v)); initial[l] = v; runtime.get(l) }
        }
        val (invalid, same) = invalid(shown, at, instances = false)
        val p = given.last()
        val lambda = e.args.last()!!
        val inside = Arguments(at, composable = false, catches = false)
        val x = lambda.real
        val calculation = if (x is LambdaExpr && x.sam == null) expand(x, p, inside) else map(lambda, inside)
        val result = runtime.cache(at.composer!!, invalid, calculation, e.type).also { it.line = e.line }
        return (if (before.isEmpty()) result else Block(before + result, e.type)).also { if (same) fixed.add(it) }
    }

    /** `key`, whose code runs right here in a group that moves with its keys. */
    private fun keyed(e: Call, at: Spot): Expr {
        val c = at.composer!!
        Span.composes(at, grouped = true)
        val items = (e.args[0]?.real as? ArrayOf)?.takeIf { a -> a.spread.none { it } }?.items ?: decline("keys in an array")
        val block = e.args[1]!!.real as? LambdaExpr ?: decline("code for a key that is no lambda")
        if (items.isEmpty()) decline("key without a key")
        val values = items.map { map(it, at) }
        val inside = Span(at, live = true)
        once(block.frame)
        val (body, result) = split(block.frame.body!!, block.frame) { map(it, inside) }
        if (inside.composes) { inside.needAll(); inside.settle() }
        inside.end { runtime.endMovable(c) }
        val all = ArrayList<Expr>()
        all.add(runtime.startMovable(c, key(), values.reduceOrNull { a, b -> runtime.joinKey(c, a, b) } ?: Const(null, Builtins.anyOrNull)))
        all.addAll(body)
        if (ends(body)) return Block(all, Builtins.nothing)
        all.add(runtime.endMovable(c))
        if (result != null) all.add(result)
        return Block(all, result?.type ?: Builtins.unit)
    }

    // ---- objects ----

    /** Whether the composition can keep objects made here. */
    private fun remembers(at: Spot): Boolean {
        if (!at.live) return false
        var p: Spot? = at
        while (p != null && p !is Routine) { if (p is Attempt) return false; p = p.outer }
        return p?.composition?.remembers != false
    }

    private fun lambda(e: LambdaExpr, at: Spot): Expr {
        val frame = e.frame
        val held = if (at.live || frame.composable) captures.of(e) else emptySet()
        if (frame.composable) return composableLambda(e, held, at)
        plain(frame, at)
        if (held.isEmpty() && !frame.suspends) { fixed.add(e); return e }
        return if (remembers(at) && canKeep(held)) remembered(e, held.map(::shown), at) else e
    }

    /** Whether the code around a place can end up in another class. */
    private fun travels(at: Spot): Boolean = generateSequence(at) { it.outer }.any { it is Routine && (it.frame.symbol?.isInline == true || it.frame.accessor != null) }

    private fun canKeep(held: Set<Any>): Boolean = held.none { it is Local && (it.isVar || it.inlineable || it.delegates != null && initial[it]?.real is PropertyRef) }

    private fun shown(what: Any): Expr = if (what is Local) runtime.get(what) else (what as ClassSymbol).let { ThisRef(it, it.self) }

    /** Keeps an object as long as the [values] in it are the same. */
    private fun remembered(e: Expr, values: List<Expr>, at: Spot): Expr {
        for (v in values) map(v, at)
        Span.composes(at, grouped = true)
        val (invalid, same) = invalid(values, at, instances = true)
        return runtime.cached(at.composer!!, invalid, e, at.code!!.frame).also { it.line = e.line; if (same) fixed.add(it) }
    }

    /** The object for a composable functional interface calls a lambda. The plugin of 2.5.0 makes a new one each time if it holds something. */
    private fun implementation(e: LambdaExpr, sam: ClassType, held: Set<Any>, at: Spot): Expr {
        e.sam = null
        retype(e)
        val made = SamWrap(composableLambda(e, held, Inside(at), tracked = false), sam).also { it.line = e.line }
        if (held.isNotEmpty()) return made
        if (!travels(at)) return HeldOnce(made, sam).also { it.line = e.line; fixed.add(it) }
        return if (remembers(at)) remembered(made, emptyList(), at) else made
    }

    /** A composable lambda that is [tracked] runs again where it has run before once it has other code, which only the composition can give it. */
    private fun composableLambda(e: LambdaExpr, held: Set<Any>, at: Spot, tracked: Boolean = held.isNotEmpty()): Expr {
        e.sam?.let { return implementation(e, it, held, at) }
        val frame = e.frame
        once(frame)
        val wanted = e.type
        val code = lambdaCode(e, at, inlined = false, null)
        val c = code.composer!!
        val unit = isUnit(settled(frame.result!!))
        if (!unit) {
            code.groupRequired = true
            val (body, result) = split(frame.body!!, frame) { map(it, code) }
            code.close { runtime.endReplace(c) }
            val marker = code.marker?.let { listOf(runtime.declare(it, runtime.marker(c))) }.orEmpty()
            frame.body = whole(listOf(runtime.startReplace(c, key())) + marker + body + if (ends(body)) emptyList() else listOf(runtime.endReplace(c)), result, frame)
            retype(e)
            return e
        }
        val skips = code.inputs.none { marks.of(it.type).isUnstable }
        if (skips && code.inputs.isNotEmpty()) code.words = code.changed.mapIndexed { i, _ -> local(runtime.numbered("\$dirty", i), Builtins.int, frame, isVar = true) }
        val (body, _) = split(frame.body!!, frame) { map(it, code) }
        code.settle()
        val start = Start(code, code.inputs, 0, emptyList(), emptyMap(), skips)
        val out = ArrayList<Expr>()
        code.marker?.let { out.add(runtime.declare(it, runtime.marker(c))) }
        if (code.compares) for ((i, w) in code.words.withIndex()) out.add(runtime.declare(w, runtime.get(code.changed[i])))
        out.addAll(start.compare(code.inputs))
        out.add(start.run(body))
        frame.body = Block(out, Builtins.unit)
        retype(e)
        if (held.isEmpty() && !travels(at)) return HeldOnce(runtime.lambda(null, key(), false, e, wanted), wanted).also { it.line = e.line; fixed.add(it) }
        val keeps = remembers(at)
        if (keeps) Span.composes(at, grouped = true)
        return runtime.lambda(if (keeps) at.composer else null, key(), tracked, e, wanted).also { it.line = e.line; if (keeps) fixed.add(it) }
    }

    /** A reference to a composable function takes a composer as well. */
    private fun composed(e: FunctionRef): FunctionRef {
        val f = e.fn
        // K2 tells the function of each parameter what the caller knows about the next one.
        if (e.bound != null && e.inputs.isNotEmpty()) decline("reference to a composable function of a value")
        val full = runtime.full(f)
        val given = f.composition!!.given
        val composer = Local("\$composer", runtime.givenComposer, false)
        val changed = List(changeWords(e.inputs.size + 1)) { Local(runtime.numbered("\$changed", it), Builtins.int, false) }
        val call = (e.call as? Discard)?.value ?: e.call
        call as Call
        val more = ArrayList<Expr>()
        more.add(runtime.on(composer))
        // The function compares the parameters itself.
        repeat(changeWords(slots(f, given))) { more.add(runtime.int(0)) }
        more.addAll(masks(f, given) { call.args[it] == null })
        val whole = call.with(full, call.dispatch, call.receiver, call.args, more)
        // What starts no group of its own gets one here.
        val grouped = isUnit(settled(f.result)) && f.modality == Modality.FINAL && !f.isInline && f.visibility != Visibility.LOCAL && !isLocal(f.owner) && f.composition!!.let { it.restarts && !it.explicit && !it.reads }
        val code = if (grouped) whole else if (isUnit(settled(call.type))) runtime.unit(listOf(runtime.startReplace(composer, key()), whole, runtime.endReplace(composer))) else {
            val result = Local("\$result", call.type, false)
            val all = listOf(runtime.startReplace(composer, key()), runtime.declare(result, whole), runtime.endReplace(composer))
            Block(all + runtime.get(result), call.type)
        }
        val type = runtime.functionType((e.inputs + composer + changed).map { it.type }, if (e.call is Discard) Builtins.unit else call.type)
        return FunctionRef(full, e.bound, type, e.inputs + composer + changed, e.receiver, if (e.call is Discard) Discard(code) else code, e.flags, e.adapted).also { it.line = e.line; it.holder = e.holder; it.name = e.name }
    }

    private fun reference(made: FunctionRef, at: Spot): Expr {
        val e = if (made.fn.composable) composed(made) else made
        val held = if (e.fn.visibility == Visibility.LOCAL && at.live) captures.of(e) else emptySet()
        val bound = e.bound?.let { map(it, at) }
        if (bound == null && held.isEmpty()) { fixed.add(e); return e }
        if (!remembers(at) || !canKeep(held) || e.adapted) return e.mapped { bound!! }
        if (bound == null) return remembered(e, held.map(::shown), at)
        val kept = local("\$bound", typeOf(bound), at.code!!.frame)
        initial[kept] = bound
        return Block(listOf(runtime.declare(kept, bound), remembered(e.with(runtime.get(kept)), held.map(::shown) + runtime.get(kept), at)), e.type)
    }
}

/** Finds what the objects for lambdas and references hold of the code around them. */
private class Captures {
    private val functions = HashMap<FunctionSymbol, Set<Any>>()
    private val classes = HashMap<SourceClass, Set<Any>>()

    fun of(e: Expr): Set<Any> = Walk().also { it.visit(e) }.result()

    /** What a local function takes from around it, with that of others it calls. */
    private fun of(f: FunctionSymbol): Set<Any> = functions[f] ?: run {
        functions[f] = emptySet()
        Walk().also { w -> f.frame?.let(w::frame) }.result().also { functions[f] = it }
    }

    private fun of(c: SourceClass): Set<Any> = classes[c] ?: run {
        classes[c] = emptySet()
        Walk().also { it.type(c) }.result().also { classes[c] = it }
    }

    private inner class Walk {
        private val own = HashSet<Any>()
        private val found = LinkedHashSet<Any>()
        fun result(): Set<Any> = found.apply { removeAll(own) }

        fun frame(f: Frame) { own.addAll(f.inputs); f.children(::visit) }

        fun type(c: SourceClass) {
            own.add(c)
            for (f in c.constructors) { f.frame?.let(::frame); f.delegation?.let(::visit) }
            c.initFrame?.let(::frame)
            c.superCall?.let(::visit)
            for ((_, d) in c.delegates) d.initial?.let(::visit)
            for (f in c.writtenFunctions) f.frame?.let(::frame)
            for (p in c.allDeclaredProperties) { p.getterFrame?.let(::frame); p.setterFrame?.let(::frame); p.initial?.let(::visit); p.delegateField?.initial?.let(::visit) }
            for (n in c.nestedList) type(n)
        }

        fun visit(e: Expr) {
            val x = e.real
            when (x) {
                is GetLocal -> found.add(x.local)
                is SetLocal -> if (x.declares) own.add(x.local) else found.add(x.local)
                is ThisRef -> found.add(x.owner)
                is SuperRef -> found.add(x.owner)
                is LambdaExpr -> frame(x.frame)
                is Try -> x.catches.forEach { own.add(it.local) }
                is DeclareClass -> type(x.symbol)
                is DeclareFunction -> { own.add(x.fn); x.fn.frame?.let(::frame) }
                is New -> (x.ctor.owner as? SourceClass)?.let { c -> if (c.anonymous) type(c) else if (c.isLocal) found.addAll(of(c)) }
                is Call -> if (x.fn.visibility == Visibility.LOCAL && x.fn.frame?.isLocalFunction == true) found.addAll(of(x.fn))
                is FunctionRef -> if (x.fn.visibility == Visibility.LOCAL && x.fn.frame?.isLocalFunction == true) found.addAll(of(x.fn))
                else -> Unit
            }
            x.children(::visit)
        }
    }
}
