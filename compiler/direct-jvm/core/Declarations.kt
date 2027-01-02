package org.jetbrains.kotlin.direct

/**
 * Resolves the bodies of a module, or only those that the classes of the files
 * [some] need. Each file is the work of one thread, so whatever other files can
 * ask of it is settled before. A thread that is alone settles for [some] files
 * only what it is asked for. The result is the files whose bodies are there.
 */
internal fun Module.resolveBodies(crew: Crew, some: Collection<SourceFile>? = null): Set<SourceFile> {
    // What the source set sees of another one is checked there.
    val own = (some ?: files).filter { complete || it.fragment === fragment }
    val settled = HashSet<SourceFile>()
    fun settle(all: Collection<SourceFile>) {
        for (file in all) file.bodies.annotated()
        for (file in all) file.bodies.offers()
        settled += all
    }
    for (file in files) file.bodies.headers()
    if (some != null && crew.size == 1) {
        for (file in files) file.bodies.later()
        settle(own)
    } else settle(files)
    pairs?.check()
    // Only what becomes a class needs code from elsewhere.
    val partial = some != null && complete
    val resolved = LinkedHashSet<SourceFile>()
    var next: List<SourceFile> = own
    while (next.isNotEmpty()) {
        settle(next - settled)
        crew.map(next, { it.ast.size }) { it.bodies.resolve() }
        resolved += next
        next = if (!partial) emptyList() else next.flatMapTo(LinkedHashSet()) { it.expands - resolved }.toList()
    }
    // What a class inherits can have its annotations there.
    val parents = if (!partial) emptySet() else own.flatMap { it.allClasses() + it.localClasses }.flatMapTo(LinkedHashSet()) { it.ancestry.keys }
    for (c in parents) if (c is SourceClass && c.file !in resolved) c.file.bodies.annotated(c)
    crew.map(own, { it.ast.size }) { it.bodies.check() }
    return resolved
}

/** The file whose bodies the thread resolves. No other file may have to resolve anything for it. */
private val working = ThreadLocal<SourceFile>()

/** Resolves the bodies of a file, on demand where a declaration takes its type from one. */
class FileBodies(private val module: Module, private val file: SourceFile) : BodyInference {
    private val running = HashSet<Any>()
    private var onDemand = false
    private var inferred: PropertySymbol? = null
    private val checks = Checks(module)
    private val annotations = Annotations(module, ::resolver)

    /** The flow at the place a local class is declared, and the names assigned in the code around it. */
    private class Place(val flow: Flow, val names: Set<String>, val pending: List<(Any) -> Boolean>, val reach: Reach)
    private val places = HashMap<SourceClass, Place>()

    /** The classes whose constructors and initializers are resolved. */
    private val constructed = HashSet<SourceClass>()

    /** Has the file tell everything only when it is asked. */
    fun later() {
        onDemand = true
        for (c in file.allClasses()) c.reader = { annotations.header(c) }
    }

    fun headers() { for (c in file.allClasses()) checks.header(c) }

    fun annotated() {
        file.settle()
        annotations.file(file)
        for (c in file.allClasses()) {
            if (onDemand) c.notes else annotations.header(c)
        }
    }

    /** Finds the types and constants that only a body tells, unless they are private to the file. */
    fun offers() {
        file.functions.forEach(::offer)
        file.properties.forEach(::offer)
        for (c in file.allClasses()) {
            if (generateSequence<ClassSymbol>(c) { it.outer }.any { it.visibility == Visibility.PRIVATE }) continue
            // An initializer has its type from the constructor it is part of, which knows what comes before.
            if (c.allDeclaredProperties.any { it.visibility != Visibility.PRIVATE && it.declaredType == null && !it.isConst && !it.delegated && c.file.ast.has(it.node, EQ) }) construct(c)
            c.allDeclaredFunctions.forEach(::offer)
            c.allDeclaredProperties.forEach(::offer)
        }
    }

    private fun offer(f: FunctionSymbol) {
        if (f.visibility == Visibility.PRIVATE) return
        f.result
        f.contract
    }

    private fun offer(p: PropertySymbol) {
        if (p.visibility == Visibility.PRIVATE) return
        if (p.isConst && p.constant == null) constant(p)
        p.type
        p.contract
    }

    fun resolve() {
        working.set(file)
        try {
            for (f in file.functions) function(f)
            for (p in file.properties) property(p)
            checks.file(file)
            for (c in file.allClasses()) classBodies(c)
            for (s in file.replaced) replaced(s)
            annotations.types()
        } finally {
            working.remove()
        }
    }

    /** The annotations are all that the code does not have from what stands behind the declaration. */
    private fun replaced(s: Any) {
        when (s) {
            is FunctionSymbol -> annotations.function(s)
            is PropertySymbol -> annotations.property(s)
            is SourceClass -> for (c in s.within) {
                annotations.header(c)
                annotated(c)
            }
        }
    }

    fun annotated(c: SourceClass) {
        for (f in c.constructors) annotations.constructor(c, f)
        for (e in c.entries) annotations.entry(e, c)
        (c.allDeclaredFunctions.filter { it.node >= 0 } + c.allDeclaredProperties).forEach(::replaced)
    }

    /** Checks what depends on the types that bodies tell. */
    fun check() {
        val classes = file.allClasses() + file.localClasses
        for (c in classes) checks.signatures(c)
        for (a in file.aliases) annotations.alias(a)
        annotations.rest(file)
        delegationCycles(classes)
    }

    private fun alone() { if (!onDemand && working.get().let { it != null && it !== file }) decline("type from a body in another file") }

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
        r.root = node
        place(frame.owner)?.let {
            r.currentFlow = it.flow
            r.foreign = it.names
            if (it.reach.limited) r.guarded = it.reach
        }
        return r
    }

    // ---- functions and properties ----

    fun checkLocal(f: FunctionSymbol) { checks.local(f); annotations.local(f) }

    /** Checks the annotations of a local variable or of an expression, which nothing keeps. */
    fun checkVariable(file: SourceFile, n: Int, scope: Scope) = annotations.variable(file, n, scope)
    fun checkExpression(file: SourceFile, n: Int, scope: Scope) = annotations.expression(file, n, scope)
    fun isComposableLambda(file: SourceFile, n: Int, scope: Scope) = module.library.composes && annotations.marked(file, n, scope)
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
        if (f.defaultsApart) defaults(f)
    }

    /** Resolves the defaults of a composable function that others can override once more, for the function that calls it with them. */
    private fun defaults(f: FunctionSymbol) {
        val n = defaultsOf(f)
        val frame = Frame(null, f.owner, f.name)
        frame.symbol = n
        frame.label = f.name
        n.frame = frame
        val classes = file.localClasses.size
        resolver(f.file!!, f.node, f.scope!!, frame).functionBody(n, f.node, frame, calls = f)
        if (file.localClasses.size != classes) decline("class in a default of a composable function that can be overridden")
        f.frame!!.defaults.clear()
    }

    override fun typeAnnotation(file: SourceFile, n: Int, scope: Scope): TypeAnnotation = annotations.type(file, n, scope)

    override fun inferResult(f: FunctionSymbol): Type {
        alone()
        if (f.frame != null) decline("recursive result type")
        val before = inferred
        inferred = null
        return body(f).also { inferred = before }
    }

    private fun body(f: FunctionSymbol): Type {
        val frame = Frame(null, f.owner, f.name)
        frame.suspends = f.isSuspend
        frame.symbol = f
        frame.label = f.name
        frame.isStatic = f.owner == null
        f.frame = frame
        val declared = f.inferred
        val result = resolver(f.file!!, f.node, f.scope!!, frame).functionBody(f, f.node, frame)
        if (!declared && result == Builtins.nothing && !f.isOverride) decline("function of type Nothing")
        return result
    }

    /** Resolves the call of `contract` alone, which other bodies can ask for before the function has one. */
    override fun contract(f: FunctionSymbol): Contract {
        alone()
        if (f.modality != Modality.FINAL || f.isOverride || f.isOperator && f.name in uncontracted) decline("contract not allowed")
        val frame = Frame(null, f.owner, f.name)
        frame.symbol = f
        frame.isStatic = f.owner == null
        val ast = f.file!!.ast
        val e = resolver(f.file!!, f.node, f.scope!!, frame).contract(f, contractCall(ast, ast.child(f.node, BLOCK)), frame)
        return ContractReader(frame, f.typeParams, f.contexts).read(e)
    }

    override fun contract(p: PropertySymbol): Contract {
        alone()
        if (p.modality != Modality.FINAL || p.isOverride) decline("contract not allowed")
        val frame = Frame(null, p.owner, p.name)
        frame.isStatic = p.owner == null
        val ast = p.file!!.ast
        val e = resolver(p.file!!, p.getterNode, accessorScope(p, frame), frame).contract(contractCall(ast, ast.child(p.getterNode, BLOCK)))
        return ContractReader(frame, emptyList(), p.contexts).read(e)
    }

    override fun isInferring(p: PropertySymbol): Boolean = p === inferred

    override fun inferType(p: PropertySymbol): Type {
        alone()
        if (!running.add(p)) decline("recursive property type")
        val before = inferred
        inferred = p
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
        inferred = before
        if (type is VarType) decline("property type")
        if (type is ClassType && type.symbol === Builtins.nothing.symbol && !type.nullable && !p.isOverride) decline("property of type Nothing")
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

    /** An initializer that is resolved ahead must not matter for which properties have a value where. */
    private fun settled(r: BodyResolver, frame: Frame, before: Set<Any>) {
        val touched = r.currentFlow.touched - before
        // No other property of a file depends on whether an initializer ever gives a value.
        if (r.currentFlow.dead && frame.owner != null || touched.any { if (it is PropertySymbol) !it.isVar || !it.initialized() else it !is Local || !r.declares(it) }) decline("initializer with side effects on values")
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
        val reads = HashSet<PropertySymbol>()
        if (owner != null) r.ahead = reads
        val e = r.full(ast.after(p.node, EQ), p.declaredType)
        settled(r, frame, before)
        if (reads.isNotEmpty()) readAhead[p] = reads
        p.initial = e
        return r to e
    }

    /** What has to have a value where the initializer of a property runs. */
    private val readAhead = HashMap<PropertySymbol, Set<PropertySymbol>>()

    private val topFrames = HashMap<SourceFile, Frame>()
    private fun topFrame(p: PropertySymbol): Frame = topFrames.getOrPut(p.file!!) {
        Frame(null, null, "<clinit>").also { it.isStatic = true; it.noReturn = true; p.file!!.initFrame = it }
    }

    fun property(p: PropertySymbol) {
        val owner = p.owner as SourceClass?
        val ast = p.file!!.ast
        if (p.param != null) { annotations.property(p); return checks.property(p) }
        if (p.explicitField) explicitField(p)
        else if (p.delegated) delegate(p)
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
        alone()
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
        if (p.isInline) frame.accessor = p
        p.getterFrame = frame
        val r = resolver(p.file!!, node, accessorScope(p, frame), frame)
        val block = ast.child(node, BLOCK)
        if (block >= 0) {
            frame.result = p.type
            frame.body = r.block(block, null, false, contract = p.contract != null)
            frame.end = ast.line(ast.end(block) - 1)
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
        if (p.contexts > 0) {
            frame.contexts = p.contexts
            frame.params = p.contextParams.map { c -> Local(c.name, c.type, false).also { it.owner = frame; it.node = c.node } }
            return LocalScope(ContextScope(frame.params, scope)).also { for (l in frame.params) if (l.name != "_") it.variables[l.name] = l }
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
        if (p.setterInline) frame.accessor = p
        p.setterFrame = frame
        val scope = LocalScope(accessorScope(p, frame))
        val value = Local(ast.name(param), p.type, false)
        value.owner = frame
        frame.params += value
        if (value.name != "_") scope.variables[value.name] = value
        val r = resolver(p.file!!, node, scope, frame)
        val block = ast.child(node, BLOCK)
        if (block >= 0) frame.end = ast.line(ast.end(block) - 1)
        frame.body = if (block >= 0) r.block(block, null, false) else {
            val e = r.full(ast.after(node, EQ), Builtins.unit)
            if (e.type != Builtins.unit && e.type != Builtins.nothing) decline("setter result")
            Discard(e)
        }
    }

    /** The field that a property declares with a type of its own. */
    fun explicitField(p: PropertySymbol): PropertySymbol {
        p.delegateField?.let { return it }
        alone()
        if (!running.add(p.name to p)) decline("recursive property type")
        val ast = p.file!!.ast
        val owner = p.owner as SourceClass?
        val node = ast.child(p.node, BACKING_FIELD)
        val value = ast.after(node, EQ)
        if (value < 0) decline("explicit backing field without a value")
        val frame = if (owner != null) initFrame(owner) else topFrame(p)
        val r = resolver(p.file!!, p.node, if (owner != null) parameters(frame, owner.inside) else LocalScope(p.scope!!), frame)
        starting(r, owner, frame)
        r.initializing = p.node
        val before = r.currentFlow.touched
        val typeNode = ast.child(node, TYPE_REFERENCE)
        val written = if (typeNode >= 0) module.typeOf(p.file!!, typeNode, p.scope!!) else null
        val e = r.full(value, written ?: p.type)
        settled(r, frame, before)
        val type = written ?: r.inferredType(r.convertOrDecline(e, p.type))
        r.convertOrDecline(e, type)
        val field = PropertySymbol(p.name)
        place(field, p, type, e)
        val get = Frame(null, owner, p.name)
        get.isStatic = owner == null
        get.result = p.type
        val read = GetField(field, if (owner == null) null else ThisRef(owner, owner.self), type)
        read.line = ast.declared(p.node)
        get.body = Return(get, r.convertOrDecline(read, p.type))
        p.getterFrame = get
        p.delegateField = field
        running.remove(p.name to p)
        return field
    }

    /** Fills in the private field that stands behind a property. */
    private fun place(field: PropertySymbol, p: PropertySymbol, type: Type, value: Expr) {
        val owner = p.owner as SourceClass?
        field.owner = owner
        field.file = p.file
        field.type = type
        field.visibility = Visibility.PRIVATE
        field.hasField = true
        field.fieldName = field.name
        field.fieldStatic = owner == null || owner.isObject
        val moved = owner != null && owner.companionObject && !owner.outer!!.isInterface
        field.fieldOwner = if (moved) owner.outer.jvmName else owner?.jvmName ?: p.file!!.facade
        field.jvmOwner = field.fieldOwner
        field.initial = value
    }

    /** A delegated property keeps its delegate in a field of its own. Its accessors call the delegate. */
    /** All uses of a generic property share one delegate, which must not keep a value whose type is an argument of one of them. */
    private fun shared(ast: Ast, p: PropertySymbol, type: Type) {
        for (i in p.node until ast.next(p.node)) if (ast.kind(i) == CLASS || ast.kind(i) == OBJECT_DECLARATION) decline("class in the delegate of a generic property")
        if (!mentionsParam(type) { it in p.typeParams }) return
        for (c in (type.classType ?: return).symbol.ancestry.keys) {
            if (c.origin == Origin.JAVA && c.id != "java/lang/Object") decline("delegate with a type parameter of the property")
            for (name in c.memberNames) if (c.properties(name).any { q -> mentionsParam(q.type) { true } }) decline("delegate with a type parameter of the property")
        }
    }

    private fun delegate(p: PropertySymbol) {
        // Its type comes first, so that the delegate does not see the property as something to call.
        if (p.declaredType == null && inferred !== p) p.type
        if (p.delegateField != null) return
        val ast = p.file!!.ast
        val owner = p.owner as SourceClass?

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
        val (holder, _) = r.delegate(ast.last(ast.child(p.node, PROPERTY_DELEGATE)), p, self(), p.declaredType, p.receiver ?: self().type)
        settled(r, frame, before)
        if (p.typeParams.isNotEmpty()) shared(ast, p, r.inferredType(holder))
        place(field, p, r.inferredType(holder), holder)
        val get = Frame(null, owner, p.name)
        get.isStatic = owner == null
        fun receiver(frame: Frame) = frame.receiver?.let { GetLocal(it, it.type) } ?: self()
        val gr = resolver(p.file!!, p.node, accessorScope(p, get), get)
        val read = gr.delegateRead(GetField(field, if (owner == null) null else self(), field.type), p, receiver(get))
        val type = p.declaredType ?: gr.publicType(read, p)
        gr.convertOrDecline(read, type)
        p.delegateType = type
        get.result = type
        read.line = p.file!!.ast.declared(p.node)
        get.body = Return(get, read)
        p.getterFrame = get
        if (p.isVar) {
            val set = Frame(null, owner, p.name)
            set.isStatic = owner == null
            set.result = Builtins.unit
            val value = Local("<set-?>", type, false)
            value.owner = set
            set.params = listOf(value)
            val sr = resolver(p.file!!, p.node, accessorScope(p, set), set)
            set.body = Discard(sr.delegateWrite(GetField(field, if (owner == null) null else self(), field.type), p, receiver(set), GetLocal(value, type)).also { it.line = read.line })
            p.setterFrame = set
        }
    }

    // ---- classes ----

    fun localClass(node: Int, name: String, scope: Scope, frame: Frame): SourceClass {
        val c = SourceClass((if (file.pack.isEmpty()) "/" else file.pack + "/") + "<local>." + name + "#" + file.number + "_" + file.localClasses.size, file, node, null, scope, file.localNames.of(node), frame)
        c.localName = name
        file.localClasses.add(c)
        return c
    }

    fun resolveLocal(c: SourceClass, flow: Flow, names: Set<String>, pending: List<(Any) -> Boolean>, reach: Reach) {
        places[c] = Place(flow, names, pending, reach)
        checks.header(c)
        val all = c.within
        all.drop(1).forEach(checks::header)
        for (k in all) { annotations.header(k); classBodies(k) }
    }

    private fun classBodies(c: SourceClass) {
        val ast = c.file.ast
        construct(c)
        for (f in c.allDeclaredFunctions) function(f)
        for (p in c.allDeclaredProperties) property(p)
        if (c.kind == ClassKind.ENUM) enumEntries(c)
        checks.members(c)
        if (ast.kind(c.node) == CLASS_BODY) decline("class form")
    }

    private fun construct(c: SourceClass) {
        if (!constructed.add(c)) return
        c.memberNames
        for (f in c.constructors) { annotations.constructor(c, f); f.traits?.let { checks.traits(it, f, c) } }
        initFrame(c)
        if (!c.isInterface) constructors(c)
        else if (c.initializers.isNotEmpty()) decline("interface initializer")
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
                annotations.header(sub)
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
            if (p.delegated || p.explicitField) {
                if (p.explicitField) explicitField(p) else delegate(p)
                init.add(SetField(p.delegateField!!, body.self(c), p.delegateField!!.initial!!))
            } else if (ast.has(n, EQ)) {
                if (p.initial == null) p.initial = body.full(ast.after(n, EQ), p.declaredType)
                else if (readAhead[p]?.all { it in body.currentFlow.assigned } == false) decline("property must be initialized")
                p.type
                initialize(p, body)
                if (!p.isConst && !isDefault(p, p.initial!!)) init.add(SetField(p, body.self(c), p.initial!!).also { it.line = p.initial!!.line })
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
            for (k in type.symbol.ancestry.keys) for (n in k.memberNames) for (f in k.functions(n)) if (f.owner !== Builtins.any.symbol) {
                f.complete()
                for (v in r.memberTypes(r.inferredType(e))) if (v.symbol.allFunctions(n).let { all -> val whole = all.none { it.symbol === f }; all.any { g -> g.symbol.origin == Origin.JAVA && g.symbol.params.size == f.params.size && g.symbol.typeParams.size != f.typeParams.size && (whole || f.params.indices.all { f.params[it].type.classType?.symbol === g.symbol.params[it].type.classType?.symbol }) } }) decline("delegate with another generic signature")
            }
            for (k in type.symbol.ancestry.keys) for (n in k.memberNames) for (p in k.properties(n)) p.complete()
            if ((c.data || c.poko != null) && type.symbol.ancestry.keys.any { it !== Builtins.any.symbol && it.isInterface && it.memberNames.any { n -> n == "equals" || n == "hashCode" || n == "toString" } }) decline("data class with a delegate for a generated member")
            val same = (e.real as? GetLocal)?.local?.let { l -> c.allDeclaredProperties.find { it.param != null && it.param!!.local === l && it.hasField && !it.isVar } }
            if (same != null) { c.delegates.add(type to same); continue }
            val field = PropertySymbol("\$\$delegate_${c.delegates.size}")
            field.owner = c
            field.file = c.file
            field.type = r.delegateType(ast.last(entry), type, e)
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
        if (c.kind == ClassKind.ENUM || c.isExpect) return null
        if (c.kind == ClassKind.ENUM_ENTRY) return r.construct(c.outer as SourceClass, c.outer.self, ast.child(ast.child(c.node, INITIALIZER_LIST), SUPER_TYPE_CALL_ENTRY))
        val parent = c.supertypes.first { !it.symbol.isInterface }
        val entry = c.superEntries.firstOrNull { ast.kind(it) == SUPER_TYPE_CALL_ENTRY }
        if (c.implicitAny && entry == null || !primary) return null
        if (c.record) return r.construct(parent.symbol, parent, -1)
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
        if (c.isExpect) { frame.body = Block(emptyList(), Builtins.unit); return }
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
        if (block >= 0) frame.end = ast.line(ast.end(block) - 1)
        frame.body = if (block >= 0) body.block(block, null, false) else Block(emptyList(), Builtins.unit)
        // K2 asks for the values again when a constructor that calls another one never ends.
        if (own && body.currentFlow.dead && open.isNotEmpty()) decline("property must be initialized")
        if (!own && open.any { p -> p !in body.currentFlow.assigned || frame.exit?.let { p !in it.assigned } == true }) decline("property must be initialized")
    }

    private fun delegationCycles(classes: List<SourceClass>) {
        for (c in classes) for (f in c.constructors) {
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
