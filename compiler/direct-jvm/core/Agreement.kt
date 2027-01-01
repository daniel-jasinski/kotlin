package org.jetbrains.kotlin.direct

/**
 * Compares what the files of a source set mean [there], where only it and what
 * it sees exist, with what they mean [here], where the classes come from. K2
 * takes the first for the class files, so that any difference is declined.
 */
internal class Agreement(private val there: Module, private val here: Module) {
    private val classes = HashMap<SourceClass, SourceClass>()

    /** Checks the files at the places [some], or all. */
    fun check(some: Set<Int>?) {
        val files = here.files.associateBy { it.number }
        val pairs = there.files.map { it to files.getValue(it.number) }
        for ((a, b) in pairs) for ((x, y) in both(classes(a), classes(b), SourceClass::node)) know(x, y)
        for ((a, b) in pairs) if (a.fragment === there.fragment && (some == null || a.number in some)) file(a, b)
    }

    private fun differs(what: String): Nothing = decline("common code with another meaning for the platform: $what")

    private fun know(a: SourceClass, b: SourceClass) {
        classes[a] = b
        for ((x, y) in both(a.nestedList.toList(), b.nestedList.toList(), SourceClass::node)) know(x, y)
        if (a.entries.size != b.entries.size) differs("entry")
        for ((name, x) in a.entryClasses) know(x, b.entryClasses[name] ?: differs("entry"))
    }

    private fun classes(f: SourceFile) = (f.classes + f.replaced.filterIsInstance<SourceClass>()).sortedBy { it.node }

    private fun <T : Any> both(a: List<T>, b: List<T>, node: (T) -> Int): List<Pair<T, T>> {
        if (a.size != b.size || a.indices.any { node(a[it]) != node(b[it]) }) differs("declarations")
        return a.zip(b)
    }

    // ---- declarations ----

    private fun file(a: SourceFile, b: SourceFile) {
        val local = both(a.localClasses, b.localClasses, SourceClass::node)
        for ((x, y) in local) know(x, y)
        for ((x, y) in both(a.functions + a.replaced.filterIsInstance<FunctionSymbol>(), (b.functions + b.replaced.filterIsInstance<FunctionSymbol>()).sortedBy { it.node }, FunctionSymbol::node)) function(x, y)
        for ((x, y) in both(a.properties + a.replaced.filterIsInstance<PropertySymbol>(), (b.properties + b.replaced.filterIsInstance<PropertySymbol>()).sortedBy { it.node }, PropertySymbol::node)) property(x, y)
        for ((x, y) in both(classes(a), classes(b), SourceClass::node) + local) whole(x, y)
        for ((x, y) in both(a.aliases, b.aliases, AliasSymbol::node)) if (!same(x.target, y.target) || !same(x.notes, y.notes)) differs("alias ${x.id}")
        if (!same(a.notes, b.notes)) differs("file annotations")
    }

    private fun whole(a: SourceClass, b: SourceClass) {
        for ((x, y) in both(a.within, b.within, SourceClass::node)) type(x, y)
    }

    private fun type(a: SourceClass, b: SourceClass) {
        fun check(fine: Boolean, what: String) { if (!fine) differs("$what of ${a.id}") }
        check(a.modality == b.modality && a.kind == b.kind, "modality")
        check(a.supertypes.size == b.supertypes.size && a.supertypes.indices.all { same(a.supertypes[it], b.supertypes[it]) }, "supertypes")
        check(bounds(a.params, b.params), "type parameters")
        for ((x, y) in both(a.aliases.values.toList(), b.aliases.values.toList(), AliasSymbol::node)) check(same(x.target, y.target), "alias")
        for ((x, y) in both(a.allDeclaredFunctions, b.allDeclaredFunctions, FunctionSymbol::node)) function(x, y)
        for ((x, y) in both(a.allDeclaredProperties, b.allDeclaredProperties, PropertySymbol::node)) property(x, y)
        for ((x, y) in both(a.constructors, b.constructors, FunctionSymbol::node)) function(x, y)
        // The code of the class behind an `expect` one is compared where it is.
        if (a.isExpect) return
        check(same(a.initFrame, b.initFrame) && same(a.superCall, b.superCall) && same(a.staticFrame, b.staticFrame), "initializers")
        check(a.delegates.size == b.delegates.size && a.delegates.indices.all { same(a.delegates[it].first, b.delegates[it].first) && same(a.delegates[it].second.initial, b.delegates[it].second.initial) }, "delegates")
        check(a.entries.indices.all { same(a.entries[it].initial, b.entries[it].initial) }, "entries")
        check(same(a.notes, b.notes) && same(a.javaNotes, b.javaNotes), "annotations")
        val x = a.sealedInheritors
        val y = b.sealedInheritors
        check((x == null) == (y == null) && (x == null || x.size == y!!.size && x.indices.all { same(x[it], y[it]) }), "subclasses")
        for (e in a.entryClasses) type(e.value, b.entryClasses.getValue(e.key))
    }

    private fun bounds(a: List<TypeParam>, b: List<TypeParam>) = a.size == b.size && a.indices.all { i ->
        a[i].name == b[i].name && a[i].bounds.size == b[i].bounds.size && a[i].bounds.indices.all { same(a[i].bounds[it], b[i].bounds[it]) }
    }

    private fun callable(a: CallableSymbol, b: CallableSymbol) {
        fun check(fine: Boolean, what: String) { if (!fine) differs("$what of $a") }
        check(bounds(a.typeParams, b.typeParams), "type parameters")
        check(same(a.receiver, b.receiver), "receiver")
        check(a.visibility == b.visibility && a.modality == b.modality, "modifiers")
        check(same(a.notes, b.notes), "annotations")
        check(same(a.contract, b.contract), "contract")
    }

    private fun same(a: List<Param>, b: List<Param>, view: Unit = Unit) = a.size == b.size && a.indices.all { same(a[it].type, b[it].type) && same(a[it].notes, b[it].notes) && value(a[it].constant, b[it].constant) }

    private fun function(a: FunctionSymbol, b: FunctionSymbol) {
        callable(a, b)
        if (!same(a.params, b.params, Unit) || !same(a.result, b.result) || a.isOperator != b.isOperator || a.isInfix != b.isInfix || a.jvmName != b.jvmName) differs("signature of $a")
        if (!same(a.delegation, b.delegation)) differs("constructor of $a")
        val x = a.frame ?: return
        if (!a.isExpect) { if (!same(x, b.frame)) differs("body of $a"); return }
        // The code for the defaults is part of the function behind it.
        val y = (here.pairs!!.of(b) as FunctionSymbol?)?.frame
        for ((l, e) in x.defaults) if (!same(e, y?.let { f -> f.defaults[f.params[x.params.indexOf(l)]] })) differs("default of $a")
    }

    private fun property(a: PropertySymbol, b: PropertySymbol) {
        callable(a, b)
        if (!same(a.type, b.type) || !same(a.contextParams, b.contextParams, Unit) || a.setterVisibility != b.setterVisibility) differs("type of $a")
        if (!same(a.fieldNotes, b.fieldNotes) || !same(a.getterNotes, b.getterNotes) || !same(a.setterNotes, b.setterNotes) || !same(a.setterParamNotes, b.setterParamNotes)) differs("annotations of $a")
        if (a.isExpect) return
        if (!same(a.getterFrame, b.getterFrame) || !same(a.setterFrame, b.setterFrame) || !same(a.initial, b.initial) || !same(a.delegateType, b.delegateType)) differs("code of $a")
        if (!same(a.delegateField?.initial, b.delegateField?.initial)) differs("delegate of $a")
        if (!value(a.constant, b.constant)) differs("value of $a")
    }

    private fun same(a: List<Note>, b: List<Note>): Boolean = a.size == b.size && a.indices.all { same(a[it], b[it]) }
    private fun same(a: Note, b: Note): Boolean = a.id == b.id && a.args.size == b.args.size && a.args.indices.all { a.args[it].first == b.args[it].first && value(a.args[it].second, b.args[it].second) }

    private fun value(a: Any?, b: Any?): Boolean = when (a) {
        is Note -> b is Note && same(a, b)
        is EntryValue -> b is EntryValue && a.name == b.name && same(a.enum, b.enum)
        is ClassValue -> b is ClassValue && same(a.type, b.type)
        is ClassName -> b is ClassName && a.name == b.name
        is UnsignedValue -> b is UnsignedValue && a.number == b.number
        is List<*> -> b is List<*> && a.size == b.size && a.indices.all { value(a[it], b[it]) }
        else -> a == b
    }

    private fun same(a: Contract?, b: Contract?): Boolean = a === b || a != null && b != null && a.effects.size == b.effects.size && a.effects.indices.all { i ->
        val x = a.effects[i]
        val y = b.effects[i]
        when (x) {
            is Returns -> y is Returns && x.value == y.value && same(x.condition, y.condition)
            is CallsInPlace -> y is CallsInPlace && x.param == y.param && x.kind == y.kind
            is HoldsIn -> y is HoldsIn && x.param == y.param && same(x.condition, y.condition)
        }
    }

    private fun same(a: Condition, b: Condition): Boolean = when (a) {
        is IsNull -> b is IsNull && a.param == b.param && a.negated == b.negated
        is IsType -> b is IsType && a.param == b.param && a.negated == b.negated && same(a.type, b.type)
        is IsTrue -> b is IsTrue && a.param == b.param
        is Opposite -> b is Opposite && same(a.condition, b.condition)
        is Combined -> b is Combined && a.and == b.and && same(a.left, b.left) && same(a.right, b.right)
    }

    // ---- what names mean ----

    /** Whether [b] is what [a] is here, which for an `expect` class is the one behind it. */
    private fun same(a: ClassSymbol?, b: ClassSymbol?): Boolean {
        if (a === b) return true
        if (a == null || b == null) return false
        if (a !is SourceClass) return b !is SourceClass && a.id == b.id
        val own = classes[a] ?: return false
        return b === own || b === own.stand
    }

    private fun same(a: CallableSymbol?, b: CallableSymbol?): Boolean {
        if (a === b) return true
        if (a == null || b == null || a.name != b.name || a.javaClass != b.javaClass) return false
        if (a is PropertySymbol && a.javaGetter != null) return same(a.javaGetter, (b as PropertySymbol).javaGetter) && same(a.javaSetter, b.javaSetter)
        if (a.origin == Origin.SOURCE && b.origin == Origin.SOURCE && a.file?.number == b.file?.number && a.node == b.node && same(a.owner, b.owner)) return !a.isExpect || !here.complete || signature(a, b)
        val owner = a.owner
        if (owner == null) return if (a.isExpect) b.isActual && b.owner == null && a.pack == b.pack && behind(a, b) else a.origin != Origin.SOURCE && b.origin == a.origin && a.jvmOwner == b.jvmOwner && signature(a, b)
        // What an `expect` class declares is exactly what stands behind that declaration.
        if (a is PropertySymbol && a.enumEntry != null) return (b as PropertySymbol).enumEntry != null && same(owner, b.owner)
        if (owner is SourceClass && owner.isExpect && a.node >= 0) {
            val e = classes[owner]?.let { c -> (if (a is FunctionSymbol) c.allDeclaredFunctions + c.constructors else c.allDeclaredProperties).find { it.node == a.node } }
            return e != null && here.pairs!!.of(e) === b
        }
        if (same(owner, b.owner)) return (a.origin == b.origin && a.origin != Origin.SOURCE || owner is SourceClass && owner.isExpect) && signature(a, b)
        // The class behind an `expect` one can override what that one only inherits.
        return here(owner)?.let { b.owner!!.ancestry.containsKey(it) } == true && signature(a, b)
    }

    /** What [c] is in the other module. */
    private fun here(c: ClassSymbol): ClassSymbol? = if (c is SourceClass) classes[c]?.let { it.stand ?: it } else if (here.java == null) c else here.library.classOrNull(c.id)

    private fun behind(a: CallableSymbol, b: CallableSymbol): Boolean {
        val file = here.files.first { it.number == a.file!!.number }
        return file.replaced.any { it is CallableSymbol && it.node == a.node && here.pairs!!.of(it) === b }
    }

    private fun signature(a: CallableSymbol, b: CallableSymbol): Boolean {
        val x = if (a is FunctionSymbol) a.inputs else (a as PropertySymbol).inputs
        val y = if (b is FunctionSymbol) b.inputs else (b as PropertySymbol).inputs
        return x.size == y.size && a.typeParams.size == b.typeParams.size && x.indices.all { alike(x[it], y[it]) }
    }

    /** Whether the types have the same classes in them. The type parameters of different members go by other names. */
    private fun alike(a: Type, b: Type): Boolean {
        val x = if (a is FlexType) a.lower else a
        val y = if (b is FlexType) b.lower else b
        return if (x is ClassType && y is ClassType) same(x.symbol, y.symbol) else x is ClassType == y is ClassType || x is ParamType || y is ParamType
    }

    private fun same(a: TypeParam, b: TypeParam): Boolean = a === b || a.name == b.name && a.variance == b.variance && place(a) == place(b)

    /** What declares the parameter. A function and what stands behind it have the same name. */
    private fun place(p: TypeParam): String = when (val o = p.owner) {
        is CallableSymbol -> o.name
        is ClassSymbol -> o.name
        else -> ""
    }

    private fun same(a: Arg, b: Arg): Boolean = a.variance == b.variance && a.name == b.name && (a.variance == Variance.STAR || same(a.type, b.type))

    fun same(a: Type?, b: Type?): Boolean {
        if (a === b) return true
        return when (a) {
            null -> false
            is ClassType -> b is ClassType && a.nullable == b.nullable && a.ext == b.ext && a.contexts == b.contexts && same(a.symbol, b.symbol) && a.args.size == b.args.size && a.args.indices.all { same(a.args[it], b.args[it]) } && written(a, b)
            is ParamType -> b is ParamType && a.nullable == b.nullable && a.definite == b.definite && same(a.param, b.param)
            is FlexType -> b is FlexType && same(a.lower, b.lower) && same(a.upper, b.upper)
            is CapturedType -> b is CapturedType && a.nullable == b.nullable && same(a.arg, b.arg) && same(a.upper, b.upper)
            is InterType -> b is InterType && a.parts.size == b.parts.size && a.parts.indices.all { same(a.parts[it], b.parts[it]) }
            is LitType -> a == b
            is VarType -> b is VarType && a.nullable == b.nullable
        }
    }

    /** Set where the metadata names the types, which has the aliases in it. */
    private var strict = true

    private inline fun loosely(compare: () -> Boolean): Boolean {
        val before = strict
        strict = false
        return compare().also { strict = before }
    }

    private fun written(a: ClassType, b: ClassType): Boolean {
        if (!strict) return true
        val x = a.written?.alias
        val y = b.written?.alias
        // An alias behind an `expect` class shows, whether or not the code names the type.
        if (x == null && (a.symbol as? SourceClass).let { it != null && it.isExpect && it.outer == null && it.id != b.symbol.id }) return y?.id == a.symbol.id
        return x?.id == y?.id && a.notes.size == b.notes.size
    }

    // ---- code ----

    private fun same(a: Frame?, b: Frame?): Boolean = loosely { frames(a, b) }
    private fun same(a: Expr?, b: Expr?): Boolean = loosely { code(a, b) }

    private fun frames(a: Frame?, b: Frame?): Boolean {
        if (a == null || b == null) return a === b
        if (a.params.size != b.params.size || a.defaults.size != b.defaults.size) return false
        if (!same(a.result, b.result) || !same(a.receiver?.type, b.receiver?.type) || a.params.indices.any { !same(a.params[it].type, b.params[it].type) }) return false
        return a.defaults.all { (l, e) -> same(e, b.defaults[b.params[a.params.indexOf(l)]]) } && same(a.body, b.body)
    }

    private fun same(a: Local?, b: Local?): Boolean = a === b || a != null && b != null && a.name == b.name && a.node == b.node && same(a.type, b.type)

    private fun types(a: List<Type>, b: List<Type>) = a.size == b.size && a.indices.all { same(a[it], b[it]) }

    private fun code(a: Expr?, b: Expr?): Boolean {
        if (a == null || b == null) return a === b
        if (a.javaClass != b.javaClass || !same(a.type, b.type)) return false
        if (!alike(a, b)) return false
        val under = ArrayList<Expr>()
        b.children { under.add(it) }
        var i = 0
        a.children { if (i >= under.size || !code(it, under[i++])) return false }
        return i == under.size
    }

    /** Whether the expressions agree, apart from those inside. Two functions, as the JVM never compiles one that is too large. */
    private fun alike(a: Expr, b: Expr): Boolean = when (a) {
        is Const -> a.value == (b as Const).value
        is GetLocal -> a.local.name == (b as GetLocal).local.name
        is SetLocal -> same(a.local, (b as SetLocal).local) && a.declares == b.declares
        is ThisRef -> same(a.owner, (b as ThisRef).owner)
        is GetProp -> same(a.prop, (b as GetProp).prop) && a.viaSuper == b.viaSuper && (a.receiver == null) == (b.receiver == null)
        is SetProp -> same(a.prop, (b as SetProp).prop) && a.viaSuper == b.viaSuper && (a.receiver == null) == (b.receiver == null)
        is Call -> same(a.fn, (b as Call).fn) && a.viaSuper == b.viaSuper && (a.receiver == null) == (b.receiver == null) && types(a.typeArgs, b.typeArgs) && filled(a.args, b.args) && a.order.contentEquals(b.order)
        is New -> same(a.ctor, (b as New).ctor) && filled(a.args, b.args) && a.order.contentEquals(b.order)
        is If -> (a.otherwise == null) == ((b as If).otherwise == null)
        else -> alikeRarely(a, b)
    }

    private fun alikeRarely(a: Expr, b: Expr): Boolean = when (a) {
        is GetField -> same(a.prop, (b as GetField).prop)
        is SetField -> same(a.prop, (b as SetField).prop)
        is ArrayOf -> same(a.element, (b as ArrayOf).element) && a.spread.contentEquals(b.spread)
        is Loop -> a.label == (b as Loop).label && a.postTest == b.postTest && (a.test == null) == (b.test == null)
        is Jump -> a.next == (b as Jump).next && a.loop.label == b.loop.label && a.loop.line == b.loop.line
        is Return -> a.target.name == (b as Return).target.name && a.target.closure == b.target.closure
        is Try -> a.catches.size == (b as Try).catches.size && a.catches.indices.all { same(a.catches[it].local, b.catches[it].local) } && (a.finally == null) == (b.finally == null)
        is Is -> same(a.target, (b as Is).target) && a.negated == b.negated
        is Cast -> same(a.target, (b as Cast).target) && a.safe == b.safe
        is Logic -> a.and == (b as Logic).and
        is Equals -> a.identity == (b as Equals).identity && a.negated == b.negated
        is Compare -> a.op == (b as Compare).op && a.byCall == b.byCall
        is LambdaExpr -> same(a.frame, (b as LambdaExpr).frame) && same(a.sam, b.sam)
        is FunctionRef -> same(a.fn, (b as FunctionRef).fn) && a.flags == b.flags && a.adapted == b.adapted && same(a.sam, b.sam) && same(a.holder, b.holder) && same(a.call, b.call)
        is PropertyRef -> same(a.prop, (b as PropertyRef).prop) && same(a.holder, b.holder)
        is SuspendWrap -> a.number == (b as SuspendWrap).number
        is ClassLit -> same(a.of, (b as ClassLit).of)
        is DeclareClass -> classes[a.symbol] === (b as DeclareClass).symbol
        is DeclareFunction -> same(a.fn.frame, (b as DeclareFunction).fn.frame) && same(a.fn.result, b.fn.result)
        is SuperRef -> same(a.owner, (b as SuperRef).owner) && same(a.parent, b.parent)
        is Step -> a.by == (b as Step).by
        is ObjectRef -> same(a.symbol, (b as ObjectRef).symbol)
        is Block, is Throw, is NotNull, is Concat, is Not, is SamWrap, is SamOrLambda, is HeldOnce, is Discard, is NoMatch -> true
        is Qualifier -> false
        is Deferred -> same(a.actual, (b as Deferred).actual)
        else -> false
    }

    private fun filled(a: Array<Expr?>, b: Array<Expr?>) = a.size == b.size && a.indices.all { (a[it] == null) == (b[it] == null) }
}
