package org.jetbrains.kotlin.direct

import org.jetbrains.kotlin.resolve.constants.evaluate.CompileTimeType
import org.jetbrains.kotlin.resolve.constants.evaluate.evalBinaryOp
import org.jetbrains.kotlin.resolve.constants.evaluate.evalUnaryOp

/** Resolves every body of a module, on demand where a declaration takes its type from one. */
class ModuleBodies(private val module: Module) : BodyInference {
    private val running = HashSet<Any>()
    private val checks = Checks(module)
    private val annotations = Annotations(module, ::resolver)

    /** The flow and the reassigned names at the place a local class is declared. */
    private class Place(val flow: Flow, val names: Set<String>, val pending: List<(Any) -> Boolean>, val reach: Int)
    private val places = HashMap<SourceClass, Place>()

    fun resolveAll() {
        for (c in module.allClasses()) checks.header(c)
        for (file in module.files) {
            for (f in file.functions) function(f)
            for (p in file.properties) property(p)
            checks.file(file)
        }
        for (c in module.allClasses()) classBodies(c)
        for (file in module.files) {
            for (a in file.aliases) annotations.alias(a)
            annotations.rest(file)
        }
    }

    private fun place(c: ClassSymbol?): Place? {
        var k = c as? SourceClass
        while (k != null) {
            places[k]?.let { return it }
            k = k.outer as? SourceClass
        }
        return null
    }

    private fun resolver(file: SourceFile, node: Int, scope: Scope, frame: Frame): BodyResolver {
        val r = BodyResolver(module, file, scope, frame)
        r.noteClosures(node)
        place(frame.owner)?.let {
            r.currentFlow = it.flow
            r.addClosures(it.names)
            if (it.reach > 0) r.guarded = it.reach
        }
        return r
    }

    // ---- functions and properties ----

    fun checkLocal(f: FunctionSymbol) { checks.local(f); annotations.local(f) }

    /** Checks the annotations of a local variable or of an expression, which nothing keeps. */
    fun checkVariable(file: SourceFile, n: Int, scope: Scope) = annotations.variable(file, n, scope)
    fun checkExpression(file: SourceFile, n: Int, scope: Scope) = annotations.expression(file, n, scope)
    fun checkBounds(t: Type) = checks.bounds(t)

    fun function(f: FunctionSymbol) {
        if (f.intrinsic != null) return
        // A use of the function may have asked for its result type before.
        if (f.frame == null) {
            val type = body(f)
            if (!f.inferred) f.result = type
        }
        checks.function(f)
        annotations.function(f)
    }

    override fun inferResult(f: FunctionSymbol): Type {
        if (f.frame != null) decline("recursive result type")
        return body(f)
    }

    private fun body(f: FunctionSymbol): Type {
        val frame = Frame(null, f.owner, f.name)
        frame.suspends = f.isSuspend
        frame.symbol = f
        frame.label = f.name
        frame.isStatic = f.owner == null
        f.frame = frame
        return resolver(f.file!!, f.node, f.scope!!, frame).functionBody(f, f.node, frame)
    }

    override fun inferType(p: PropertySymbol): Type {
        if (!running.add(p)) decline("recursive property type")
        val ast = p.file!!.ast
        val owner = p.owner as SourceClass?
        val type = when {
            p.delegated -> { delegate(p); p.delegateType ?: decline("recursive property type") }
            ast.has(p.node, EQ) -> {
                val (r, _) = initializer(p, owner)
                r.publicType(p.initial!!, p)
            }
            else -> getter(p)
        }
        running.remove(p)
        if (type is VarType) decline("property type")
        if (type is ClassType && type.symbol === Builtins.nothing.symbol && !type.nullable) decline("property of type Nothing")
        return type
    }

    private fun initFrame(c: SourceClass): Frame = c.initFrame ?: Frame(null, c, "<init>").also { frame ->
        c.initFrame = frame
        frame.isStatic = c.isObject
        frame.noReturn = true
        val primary = c.primary ?: return@also
        frame.symbol = primary
        frame.params = primary.params.map { p ->
            Local(p.name, p.type, false).also {
                it.owner = frame
                it.node = p.node
                it.shared = p.node >= 0 && c.file.ast.has(p.node, KW_VAR)
                p.local = it
            }
        }
    }

    /** The parameters a class body sees. One that declares a property is that property there. */
    private fun parameters(frame: Frame, over: Scope): LocalScope {
        val scope = LocalScope(over)
        val ast = (frame.owner as SourceClass?)?.file?.ast
        for (l in frame.params) if (ast == null || !ast.has(l.node, KW_VAL) && !ast.has(l.node, KW_VAR)) scope.variables[l.name] = l
        return scope
    }

    /** Marks [r] as code that runs while an instance of [c] or the statics of the file are being set up. */
    private fun starting(r: BodyResolver, c: SourceClass?, frame: Frame) {
        r.constructing = c
        r.constructingFrame = frame
        r.pending = place(c)?.pending.orEmpty()
        val enum = if (c?.kind == ClassKind.ENUM_ENTRY) c.outer else c
        if (enum?.kind == ClassKind.ENUM) r.pending += { s -> s === enum.companion || s is PropertySymbol && s.enumEntry === enum }
    }

    /** Resolves an initializer ahead of the constructor it is part of, or outside any class. */
    private fun initializer(p: PropertySymbol, owner: SourceClass?): Pair<BodyResolver, Expr> {
        val ast = p.file!!.ast
        val frame = if (owner != null) initFrame(owner) else topFrame(p)
        val scope = if (owner != null) parameters(frame, owner.inside) else LocalScope(p.scope!!)
        val r = resolver(p.file!!, p.node, scope, frame)
        starting(r, owner, frame)
        r.initializing = p.node
        val before = r.currentFlow.touched
        val e = r.full(ast.after(p.node, EQ), p.declaredType)
        if (r.currentFlow.touched != before || r.currentFlow.dead) decline("initializer with side effects on values")
        p.initial = e
        return r to e
    }

    private val topFrames = HashMap<SourceFile, Frame>()
    private fun topFrame(p: PropertySymbol): Frame = topFrames.getOrPut(p.file!!) {
        Frame(null, null, "<clinit>").also { it.isStatic = true; it.noReturn = true; p.file!!.initFrame = it }
    }

    fun property(p: PropertySymbol) {
        val owner = p.owner as SourceClass?
        val ast = p.file!!.ast
        if (p.param != null) { annotations.property(p); return checks.property(p) }
        if (p.delegated) delegate(p)
        else if (owner == null && ast.has(p.node, EQ)) {
            if (p.initial == null) initializer(p, null)
            initialize(p, resolver(p.file!!, p.node, p.scope!!, topFrame(p)))
        }
        val declared = p.type
        if (p.customGetter && p.getterFrame == null) getter(p)
        if (p.setterNode >= 0 && p.setterFrame == null) setter(p)
        if (declared !== p.type) decline("property type")
        if (owner == null && p.hasField && p.initial == null && !p.isLateinit) decline("property must be initialized")
        annotations.property(p)
        checks.property(p)
    }

    /** Finds the value of a constant ahead of the class it is in. */
    fun constant(p: PropertySymbol) {
        val owner = p.owner as SourceClass? ?: return property(p)
        if (!p.file!!.ast.has(p.node, EQ)) return
        if (!running.add(p.name to p)) decline("recursive constant")
        if (p.initial == null) initializer(p, owner)
        initialize(p, resolver(p.file!!, p.node, p.scope!!, initFrame(owner)))
        running.remove(p.name to p)
    }

    /** Converts the initializer to the declared type and folds constants. */
    private fun initialize(p: PropertySymbol, r: BodyResolver) {
        val e = r.convertOrDecline(p.initial!!, p.type)
        if (p.isConst) p.constant = Constants.of(e, p.type) ?: decline("const initializer")
    }

    private fun getter(p: PropertySymbol): Type {
        val ast = p.file!!.ast
        val node = p.getterNode
        val frame = Frame(null, p.owner, p.name)
        frame.isStatic = p.owner == null
        p.getterFrame = frame
        val r = resolver(p.file!!, node, accessorScope(p, frame), frame)
        val block = ast.child(node, BLOCK)
        if (block >= 0) {
            frame.result = p.type
            frame.body = r.block(block, null, false)
            if (!r.currentFlow.dead && p.type != Builtins.unit) decline("missing return")
            return p.type
        }
        val declared = p.declaredType
        if (declared != null) frame.result = declared
        val e = r.full(ast.after(node, EQ), declared)
        val type = declared ?: r.publicType(e, p)
        r.convertOrDecline(e, type)
        frame.result = type
        frame.body = Return(frame, e).also { it.line = e.line }
        return type
    }

    private fun accessorScope(p: PropertySymbol, frame: Frame): Scope {
        var scope = p.scope!!
        p.receiver?.let {
            val self = Local("\$this\$${p.name}", it, false)
            self.owner = frame
            frame.receiver = self
            scope = ReceiverScope(self, p.name, scope)
        }
        return LocalScope(if (p.hasField) FieldScope(p, scope) else scope)
    }

    private fun setter(p: PropertySymbol) {
        val ast = p.file!!.ast
        val node = p.setterNode
        if (!p.isVar) decline("setter of a value")
        val list = ast.child(node, VALUE_PARAMETER_LIST)
        if (list < 0 || !ast.has(node, BLOCK) && !ast.has(node, EQ)) return
        val param = ast.child(list, VALUE_PARAMETER)
        val typeNode = ast.child(param, TYPE_REFERENCE)
        if (typeNode >= 0 && module.typeOf(p.file!!, typeNode, p.scope!!) != p.type) decline("setter parameter type")
        ast.each(ast.child(param, MODIFIER_LIST)) { if (ast.kind(it) != ANNOTATION_ENTRY) decline("setter parameter") }
        if (ast.has(param, EQ)) decline("setter parameter")
        val frame = Frame(null, p.owner, p.name)
        frame.isStatic = p.owner == null
        frame.result = Builtins.unit
        p.setterFrame = frame
        val scope = LocalScope(accessorScope(p, frame))
        val value = Local(ast.name(param), p.type, false)
        value.owner = frame
        frame.params = listOf(value)
        if (value.name != "_") scope.variables[value.name] = value
        val r = resolver(p.file!!, node, scope, frame)
        val block = ast.child(node, BLOCK)
        frame.body = if (block >= 0) r.block(block, null, false) else {
            val e = r.full(ast.after(node, EQ), Builtins.unit)
            if (e.type != Builtins.unit && e.type != Builtins.nothing) decline("setter result")
            Discard(e)
        }
    }

    /** A delegated property keeps its delegate in a field of its own. Its accessors call the delegate. */
    private fun delegate(p: PropertySymbol) {
        if (p.delegateField != null) return
        val ast = p.file!!.ast
        val owner = p.owner as SourceClass?
        if (p.receiver != null || p.typeParams.isNotEmpty()) decline("delegated extension property")
        if (owner?.kind == ClassKind.INTERFACE) decline("delegated interface property")
        val field = PropertySymbol(p.name + "\$delegate")
        p.delegateField = field
        val frame = if (owner != null) initFrame(owner) else topFrame(p)
        val scope = if (owner != null) parameters(frame, owner.inside) else LocalScope(p.scope!!)
        val r = resolver(p.file!!, p.node, scope, frame)
        starting(r, owner, frame)
        r.initializing = p.node
        fun self(): Expr = if (owner == null) Const(null, Builtins.nothingOrNull) else ThisRef(owner, owner.self)
        val before = r.currentFlow.touched
        val (holder, _) = r.delegate(ast.last(ast.child(p.node, PROPERTY_DELEGATE)), p, self(), p.declaredType)
        if (r.currentFlow.touched != before || r.currentFlow.dead) decline("initializer with side effects on values")
        field.owner = owner
        field.file = p.file
        field.type = r.inferredType(holder)
        field.visibility = Visibility.PRIVATE
        field.hasField = true
        field.fieldName = field.name
        field.fieldStatic = owner == null || owner.isObject
        val moved = owner != null && owner.companionObject && !owner.outer!!.isInterface
        field.fieldOwner = if (moved) owner.outer.jvmName else owner?.jvmName ?: p.file!!.facade
        field.jvmOwner = field.fieldOwner
        field.initial = holder
        val get = Frame(null, owner, p.name)
        get.isStatic = owner == null
        val gr = resolver(p.file!!, p.node, p.scope!!, get)
        val read = gr.delegateRead(GetField(field, if (owner == null) null else self(), field.type), p, self())
        val type = p.declaredType ?: gr.inferredType(read)
        gr.convertOrDecline(read, type)
        p.delegateType = type
        get.result = type
        get.body = Return(get, read)
        p.getterFrame = get
        if (p.isVar) {
            val set = Frame(null, owner, p.name)
            set.isStatic = owner == null
            set.result = Builtins.unit
            val value = Local("<set-?>", type, false)
            value.owner = set
            set.params = listOf(value)
            val sr = resolver(p.file!!, p.node, p.scope!!, set)
            set.body = Discard(sr.delegateWrite(GetField(field, if (owner == null) null else self(), field.type), p, self(), GetLocal(value, type)))
            p.setterFrame = set
        }
    }

    // ---- classes ----

    fun localClass(from: BodyResolver, file: SourceFile, node: Int, name: String, scope: Scope, frame: Frame): SourceClass {
        val c = SourceClass((if (file.pack.isEmpty()) "/" else file.pack + "/") + "<local>." + name + "#" + module.localClasses.size, file, node, null, scope, file.localNames.of(node), frame)
        c.localName = name
        module.localClasses.add(c)
        return c
    }

    fun resolveLocal(c: SourceClass, flow: Flow, names: Set<String>, pending: List<(Any) -> Boolean>, reach: Int) {
        places[c] = Place(flow.forgetVars(), names, pending, reach)
        checks.header(c)
        for (k in c.nestedList) checks.header(k)
        classBodies(c)
        for (k in c.nestedList) classBodies(k)
    }

    private fun classBodies(c: SourceClass) {
        val ast = c.file.ast
        c.memberNames
        annotations.header(c)
        for (f in c.constructors) annotations.constructor(c, f)
        initFrame(c)
        if (!c.isInterface) constructors(c)
        else if (c.initializers.isNotEmpty()) decline("interface initializer")
        for (f in c.allDeclaredFunctions) function(f)
        for (p in c.allDeclaredProperties) property(p)
        if (c.kind == ClassKind.ENUM) enumEntries(c)
        checks.members(c)
        if (ast.kind(c.node) == CLASS_BODY) decline("class form")
    }

    private fun enumEntries(c: SourceClass) {
        val ast = c.file.ast
        val frame = Frame(null, c, "<clinit>")
        frame.isStatic = true
        frame.noReturn = true
        c.staticFrame = frame
        for (entry in c.entries) {
            annotations.entry(entry, c)
            val sub = c.entryClasses[entry.name]
            if (sub != null) {
                checks.header(sub)
                classBodies(sub)
                entry.initial = New(sub.constructors.single(), null, emptyArray(), c.self)
                continue
            }
            val call = ast.child(ast.child(entry.node, INITIALIZER_LIST), SUPER_TYPE_CALL_ENTRY)
            val scope = LocalScope(c.staticInside)
            val r = resolver(c.file, entry.node, scope, frame)
            r.constructingFrame = frame
            r.pending = listOf { s -> s === c.companion || s is PropertySymbol && s.enumEntry === c && s.node >= entry.node }
            entry.initial = r.construct(c, c.self, call)
        }
        if (c.entries.isNotEmpty() && c.modality == Modality.ABSTRACT) decline("abstract enum")
    }

    private fun constructors(c: SourceClass) {
        val ast = c.file.ast
        val frame = initFrame(c)
        val primary = c.primary
        val init = ArrayList<Expr>()
        val header = ClassScope(c, c.header, static = true)
        if (primary != null) {
            primary.frame = frame
            val scope = LocalScope(header)
            val r = resolver(c.file, c.node, scope, frame)
            starting(r, c, frame)
            r.constructing = null
            frame.beforeSuper = c
            r.defaults(primary, frame, scope)
            c.superCall = superCall(c, r, true)
            byDelegates(c, r)
            frame.beforeSuper = null
        } else {
            if (c.superEntries.any { ast.kind(it) == SUPER_TYPE_CALL_ENTRY || ast.kind(it) == DELEGATED_SUPER_TYPE_ENTRY }) decline("supertype initialized without a primary constructor")
        }
        val body = resolver(c.file, c.node, parameters(frame, c.inside), frame)
        starting(body, c, frame)
        for (n in c.initializers) {
            if (body.currentFlow.dead) decline("unreachable code")
            body.initializing = n
            if (ast.kind(n) == CLASS_INITIALIZER) {
                init.add(Discard(body.block(ast.child(n, BLOCK), null, false)))
                continue
            }
            val p = c.allDeclaredProperties.first { it.node == n }
            if (p.delegated) {
                delegate(p)
                init.add(SetField(p.delegateField!!, body.self(c), p.delegateField!!.initial!!))
            } else if (ast.has(n, EQ)) {
                if (p.initial == null) p.initial = body.full(ast.after(n, EQ), p.declaredType)
                p.type
                initialize(p, body)
                if (!p.isConst && !isDefault(p, p.initial!!)) init.add(SetField(p, body.self(c), p.initial!!).also { it.line = ast.line(ast.start(n)) })
            }
        }
        frame.body = Block(init, Builtins.unit)
        frame.result = Builtins.unit
        val open = c.allDeclaredProperties.filter { p -> p.hasField && p.param == null && !ast.has(p.node, EQ) && !p.isLateinit && !p.delegated }
        if (primary != null && body.currentFlow.dead && open.isNotEmpty()) decline("property must be initialized")
        if (primary != null && open.any { it !in body.currentFlow.assigned }) decline("property must be initialized")
        for (f in c.constructors) if (!f.primary) secondary(c, f, open, body.currentFlow)
    }

    /** `by` supertypes: a field for each delegate, except where the delegate is a constructor property. */
    private fun byDelegates(c: SourceClass, r: BodyResolver) {
        val ast = c.file.ast
        for (entry in c.superEntries) {
            if (ast.kind(entry) != DELEGATED_SUPER_TYPE_ENTRY) continue
            val type = module.typeOf(c.file, ast.child(entry, TYPE_REFERENCE), c.header) as ClassType
            if (!type.symbol.isInterface) decline("delegation to a class")
            val e = r.convertOrDecline(r.full(ast.last(entry), type), type)
            val field = PropertySymbol("\$\$delegate_${c.delegates.size}")
            field.owner = c
            field.file = c.file
            field.type = r.inferredType(e)
            field.hasField = true
            field.visibility = Visibility.PRIVATE
            field.fieldName = field.name
            val moved = c.companionObject && !c.outer!!.isInterface
            field.fieldOwner = if (moved) c.outer.jvmName else c.jvmName
            field.fieldStatic = c.isObject
            field.initial = e
            c.delegates.add(type to field)
        }
    }

    private fun superCall(c: SourceClass, r: BodyResolver, primary: Boolean): New? {
        val ast = c.file.ast
        if (c.kind == ClassKind.ENUM) return null
        if (c.kind == ClassKind.ENUM_ENTRY) return r.construct(c.outer as SourceClass, c.outer.self, ast.child(ast.child(c.node, INITIALIZER_LIST), SUPER_TYPE_CALL_ENTRY))
        val parent = c.supertypes.first { !it.symbol.isInterface }
        val entry = c.superEntries.firstOrNull { ast.kind(it) == SUPER_TYPE_CALL_ENTRY }
        if (parent.symbol === Builtins.any.symbol && entry == null) return null
        if (!primary) return null
        if (entry == null) decline("superclass is not initialized")
        return r.construct(parent.symbol, parent, entry)
    }

    private fun secondary(c: SourceClass, f: FunctionSymbol, open: List<PropertySymbol>, afterInit: Flow) {
        val ast = c.file.ast
        val frame = Frame(null, c, "<init>")
        frame.symbol = f
        frame.result = Builtins.unit
        f.frame = frame
        frame.params = f.params.map { p ->
            Local(p.name, p.type, false).also {
                it.owner = frame
                it.node = p.node
                p.local = it
            }
        }
        val scope = LocalScope(ClassScope(c, c.header, static = true))
        val r = resolver(c.file, f.node, scope, frame)
        starting(r, c, frame)
        r.constructing = null
        frame.beforeSuper = c
        frame.noReturn = true
        r.defaults(f, frame, scope)
        val call = ast.child(f.node, CONSTRUCTOR_DELEGATION_CALL)
        val target = ast.child(call, CONSTRUCTOR_DELEGATION_REFERENCE)
        val own = target >= 0 && ast.has(target, KW_THIS)
        val explicit = target >= 0 && ast.first(target) >= 0
        if (c.primary != null && !own) decline("primary constructor call expected")
        val parent = c.supertypes.first { !it.symbol.isInterface }
        f.delegation = when {
            own -> r.construct(c, c.self, call).also { if (it.ctor === f) decline("cyclic constructor delegation"); f.delegatesToThis = true }
            c.kind == ClassKind.ENUM -> if (explicit) decline("enum super call") else null
            parent.symbol === Builtins.any.symbol && !explicit -> null
            else -> r.construct(parent.symbol, parent, if (explicit) call else -1)
        }
        frame.beforeSuper = null
        frame.noReturn = false
        val body = resolver(c.file, f.node, parameters(frame, c.inside), frame)
        starting(body, c, frame)
        body.initializing = Int.MAX_VALUE
        body.currentFlow = r.currentFlow.withAssignments(if (own) open.fold(afterInit) { flow, p -> flow.assign(p) } else afterInit)
        val block = ast.child(f.node, BLOCK)
        frame.body = if (block >= 0) body.block(block, null, false) else Block(emptyList(), Builtins.unit)
        if (!own && open.any { p -> !body.currentFlow.dead && p !in body.currentFlow.assigned || frame.exit?.let { p !in it.assigned } == true }) decline("property must be initialized")
    }

    fun checkDelegationCycles() {
        for (c in module.allClasses() + module.localClasses) for (f in c.constructors) {
            var at: FunctionSymbol? = f
            var steps = 0
            while (at != null && at.delegatesToThis) {
                at = at.delegation!!.ctor
                if (++steps > c.constructors.size) decline("cyclic constructor delegation")
            }
        }
    }
}

/** Whether a new field already holds the value. The JVM backend leaves out such an initializer, which running code can observe. */
internal fun isDefault(p: PropertySymbol, e: Expr): Boolean {
    if (e is Const && e.value == null) return true
    val v = Constants.of(e, p.type) ?: return false
    return !p.type.nullable && p.type.classType?.symbol?.id in primitives && when (v) {
        is Boolean -> !v
        is Char -> v.code == 0
        is Float -> v.equals(0.0f)
        is Double -> v.equals(0.0)
        is Number -> v.toLong() == 0L
        else -> false
    }
}

/** Compile-time values, with the arithmetic of the language on literals and constants. */
internal object Constants {
    fun of(e: Expr, type: Type): Any? {
        val v = value(e) ?: return null
        return coerce(v, type)
    }

    fun valueOrNull(e: Expr): Any? = value(e)

    fun coerce(v: Any, type: Type): Any? = when (type.classType?.takeIf { !it.nullable }?.symbol?.id) {
        "kotlin/Int" -> (v as? Number)?.toInt()
        "kotlin/Long" -> (v as? Number)?.toLong()
        "kotlin/Short" -> (v as? Number)?.toInt()?.toShort()
        "kotlin/Byte" -> (v as? Number)?.toInt()?.toByte()
        "kotlin/Float" -> v as? Float
        "kotlin/Double" -> v as? Double
        "kotlin/Char" -> v as? Char
        "kotlin/Boolean" -> v as? Boolean
        "kotlin/String" -> v as? String
        else -> null
    }

    /** Arithmetic on unsigned numbers is left to run time. */
    private fun isUnsigned(t: Type) = (if (t is LitType) t.default() else t).classType?.symbol?.id in unsignedIntegers

    private fun kind(t: Type): CompileTimeType? = when (t.classType?.takeIf { !it.nullable }?.symbol?.id) {
        "kotlin/Int" -> CompileTimeType.INT
        "kotlin/Long" -> CompileTimeType.LONG
        "kotlin/Short" -> CompileTimeType.SHORT
        "kotlin/Byte" -> CompileTimeType.BYTE
        "kotlin/Float" -> CompileTimeType.FLOAT
        "kotlin/Double" -> CompileTimeType.DOUBLE
        "kotlin/Char" -> CompileTimeType.CHAR
        "kotlin/Boolean" -> CompileTimeType.BOOLEAN
        "kotlin/String" -> CompileTimeType.STRING
        else -> null
    }

    private fun binary(name: String, s: Type, a: Any, t: Type, b: Any): Any? {
        // Comparisons of floating point numbers follow the static types, which the operation does not know.
        if (a is Float || a is Double || b is Float || b is Double) if (name == "equals" || name == "compareTo") return null
        val p = kind(if (s is LitType) s.default() else s) ?: return null
        val q = kind(if (t is LitType) t.default() else t) ?: return null
        if (name == "get" && a is String && b is Number && b.toInt() !in a.indices) decline("constant index out of range")
        if ((name == "div" || name == "rem") && b !is Float && b !is Double && (a !is Float && a !is Double) && (b as? Number)?.toLong() == 0L) return null
        return evalBinaryOp(name, p, coerce(a, if (s is LitType) s.default() else s) ?: return null, q, coerce(b, if (t is LitType) t.default() else t) ?: return null)
    }

    private fun call(e: Call): Any? {
        val f = e.fn
        if (f.origin != Origin.BUILTIN) return null
        val self = e.dispatch ?: e.receiver ?: return null
        val a = value(self) ?: return null
        val t = if (self.type is LitType) (self.type as LitType).default() else self.type
        if (e.args.isEmpty()) return evalUnaryOp(f.name, kind(t) ?: return null, coerce(a, t) ?: return null)
        val other = e.args.singleOrNull() ?: return null
        // The operand has the type of the parameter where a literal could have several.
        return binary(f.name, t, a, if (other.type is LitType) f.params[0].type else other.type, value(other) ?: return null)
    }

    fun value(e: Expr): Any? = when (e) {
        is Const -> e.value?.takeIf { !isUnsigned(e.type) }?.let { v -> if (e.type is LitType) v else coerce(v, e.type) ?: v }
        is GetProp -> if (e.prop.isConst && e.dispatch.let { it == null || it is ObjectRef || it is ThisRef }) e.prop.constantValue() else null
        is Concat -> {
            val parts = e.parts.map { value(it) }
            if (parts.any { it == null }) null else parts.joinToString("")
        }
        is Not -> (value(e.value) as? Boolean)?.not()
        is Logic -> (value(e.left) as? Boolean)?.let { a -> (value(e.right) as? Boolean)?.let { b -> if (e.and) a && b else a || b } }
        is Equals -> if (e.identity) null else value(e.left)?.let { a -> value(e.right)?.let { b -> binary("equals", e.left.type, a, e.right.type, b) as? Boolean } }?.let { it != e.negated }
        is Compare -> {
            val a = value(e.left)
            val b = value(e.right)
            val order = if (a == null || b == null) null else if (e.byCall) a as? Int else binary("compareTo", e.left.type, a, e.right.type, b) as? Int
            order?.let { when (e.op) { LT -> it < 0; GT -> it > 0; LTEQ -> it <= 0; else -> it >= 0 } }
        }
        is Call -> call(e)
        else -> null
    }
}

/** The value of a constant, resolving its initializer if nothing has yet. */
internal fun PropertySymbol.constantValue(): Any? {
    if (constant == null && isConst && origin == Origin.SOURCE) file!!.module.bodies.constant(this)
    return constant
}
