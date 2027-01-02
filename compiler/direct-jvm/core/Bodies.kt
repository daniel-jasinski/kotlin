package org.jetbrains.kotlin.direct

import org.jetbrains.kotlin.load.java.setMethodName
import org.jetbrains.kotlin.metadata.ProtoBuf
import org.jetbrains.kotlin.metadata.deserialization.Flags
import org.jetbrains.kotlin.name.Name

/** What runs all that is in it. */
private val straight = KindSet(PROPERTY, CALL_EXPRESSION, DOT_QUALIFIED_EXPRESSION, VALUE_ARGUMENT_LIST, VALUE_ARGUMENT, LAMBDA_ARGUMENT, LAMBDA_EXPRESSION, PARENTHESIZED, RETURN, THROW)

private val binaryNames = mapOf(
    PLUS to "plus", MINUS to "minus", MUL to "times", DIV to "div", PERC to "rem", RANGE to "rangeTo", RANGE_UNTIL to "rangeUntil",
    PLUSEQ to "plus", MINUSEQ to "minus", MULTEQ to "times", DIVEQ to "div", PERCEQ to "rem",
)

private val counters = setOf("kotlin/Int", "kotlin/Long", "kotlin/Char")
private val searches = setOf("contains", "containsAll", "containsKey", "containsValue", "get", "getOrDefault", "remove", "removeAll", "retainAll", "indexOf", "lastIndexOf")
private val whole = setOf("kotlin/Int", "kotlin/Long", "kotlin/Short", "kotlin/Byte", "kotlin/Char", "kotlin/Boolean")

/** Resolves the statements and expressions of one declaration into a body tree. */
class BodyResolver(module: Module, file: SourceFile, start: Scope, first: Frame) : CallResolver(module, file) {
    init {
        scope = start
        frame = first
        contextual = generateSequence(start) { it.parent }.any { it is ContextScope }
    }

    /** The variables that the code around a local class assigns. */
    var foreign: Set<String> = emptySet()
    private val around: Set<String> get() = foreign + assignedNames(ast, root)
    private val loops = ArrayList<Loop>()
    var currentFlow: Flow
        get() = flow
        set(value) { flow = value }

    fun implicitThisOf(s: Scope): Expr? = implicitThis(s)
    fun self(c: SourceClass): Expr = ThisRef(c, c.self)

    /** Hides what the names of parameters mean outside, for the defaults of earlier ones. */
    private fun ahead(f: FunctionSymbol, params: LocalScope) {
        if (f.params.any { it.default }) for (p in f.params) if (p.name != "_") params.variables[p.name] = Local(p.name, p.type, false).also { it.ahead = true }
    }

    /** Resolves the default values of constructor parameters, each in sight of the ones before it. */
    fun defaults(f: FunctionSymbol, into: Frame, params: LocalScope) = within(params) {
        ahead(f, params)
        for ((i, p) in f.params.withIndex()) {
            val l = into.params[i]
            if (p.default) into.defaults[l] = default(p, i)
            params.variables[p.name] = l
        }
    }

    /** The default value of a parameter, which for that of an `actual` function the `expect` one states. */
    private fun default(p: Param, i: Int): Expr {
        val e = p.expected ?: return convertOrDecline(full(ast.after(p.node, EQ), p.type), p.type)
        val pairs = module.pairs!!
        val shadow = pairs.shadow(e)
        val around = generateSequence(scope.parent) { it.parent }.takeWhile { it is ReceiverScope || it is ContextScope }.toList()
        val outer = around.asReversed().fold(pairs.around(e, shadow)) { s, k -> if (k is ReceiverScope) ReceiverScope(k.local, k.label, s) else ContextScope((k as ContextScope).locals, s) }
        val r = BodyResolver(module, shadow, LocalScope(outer).also { it.variables.putAll(locals().variables) }, frame)
        r.root = e.params[i].node
        r.constructingFrame = constructingFrame
        r.pending = pending
        return r.convertOrDecline(r.full(shadow.ast.after(e.params[i].node, EQ), p.type), p.type).also { if (shadow.localClasses.isNotEmpty()) decline("class in the default of an expect function") }
    }

    /** A constructor call written as a supertype, an enum entry or a delegation. */
    fun construct(c: ClassSymbol, type: ClassType, n: Int): New {
        val vars = open.size
        val lambdas = postponed.size
        val args = if (n < 0) emptyList() else arguments(n)
        val list = when {
            c.inner -> innerConstructors(c, implicits().firstOrNull { e -> memberTypes(e.type).any { it.symbol.ancestry.containsKey(c.outer!!) } } ?: decline("inner superclass"))
            c.kind == ClassKind.ENUM -> c.constructors.filter { !it.hidden }.map { Candidate(it, null, null, null, true) }
            else -> c.constructors.filter { canSee(it, null) || !it.hidden && it.visibility == Visibility.PROTECTED && it.origin != Origin.SOURCE }.map { Candidate(it, null, null, null, true) }
        }
        val types = type.args.take(c.params.size - if (c.inner) c.outer!!.params.size else 0).map { it.type }.ifEmpty { null }
        val applied = choose(only(list.map { Candidate(it.fn, it.owner, it.dispatch, null, true) }), args, types, null) ?: decline("unresolved constructor")
        val e = finish(applied, args, null, false, vars, lambdas, types)
        e.line = if (n < 0) 0 else ast.line(ast.start(n))
        if (c.inner && e.type != type) decline("inner superclass")
        return e as New
    }

    var root = -1
    fun declares(l: Local): Boolean = l.node in root until ast.next(root)

    /** What the code of a closure at [n] knows, which runs at some later time. */
    private fun inClosure(n: Int): Flow = flow.forgetNames(changedLater(n)).alive()

    private val later = HashMap<Int, Set<String>>()
    private fun changedLater(n: Int): Set<String> = later.getOrPut(n) { assignedAfter(ast, root, n) }

    private inline fun <T> within(s: Scope, block: () -> T): T {
        val saved = scope
        scope = s
        try { return block() } finally { scope = saved }
    }

    // ---- statements ----

    private fun literal(n: Int, value: Boolean): Boolean = if (ast.kind(n) == PARENTHESIZED) literal(ast.last(n), value) else ast.kind(n) == BOOLEAN_CONSTANT && ast.raw(n) == value.toString()

    /** Whether the value comes from branches, which decide on their types together. */
    private fun branches(n: Int): Boolean = when (ast.kind(n)) {
        IF, WHEN, TRY -> true
        PARENTHESIZED, LABELED_EXPRESSION, ANNOTATED_EXPRESSION -> ast.last(n).let { it >= 0 && branches(it) }
        BINARY_EXPRESSION -> ast.kind(ast.first(ast.child(n, OPERATION_REFERENCE))) == ELVIS
        else -> false
    }

    /** The type of the field for what implements [type], which [n] gives as [e]. Branches and `!!` take the type that is asked of them. */
    fun delegateType(n: Int, type: ClassType, e: Expr): Type = if (branches(n) || unwraps(n)) type else inferredType(e)

    private fun unwraps(n: Int): Boolean = when (ast.kind(n)) {
        PARENTHESIZED, LABELED_EXPRESSION, ANNOTATED_EXPRESSION -> ast.last(n).let { it >= 0 && unwraps(it) }
        POSTFIX_EXPRESSION -> ast.kind(ast.first(ast.child(n, OPERATION_REFERENCE))) == EXCLEXCL
        else -> false
    }

    override fun givesLambda(n: Int): Boolean = n >= 0 && when (ast.kind(n)) {
        LAMBDA_EXPRESSION -> true
        IF -> ast.has(n, KW_ELSE) && (givesLambda(ast.first(ast.child(n, THEN))) || givesLambda(ast.first(ast.child(n, ELSE))))
        WHEN -> ast.children(n, WHEN_ENTRY).any { givesLambda(ast.last(it)) }
        BLOCK -> givesLambda(ast.last(n))
        PARENTHESIZED -> givesLambda(ast.last(n))
        BINARY_EXPRESSION -> branches(n) && (givesLambda(ast.first(n)) || givesLambda(ast.last(n)))
        TRY -> givesLambda(ast.child(n, BLOCK)) || ast.children(n, CATCH).any { givesLambda(ast.child(it, BLOCK)) }
        else -> false
    }

    /** The parameters of lambdas that leave their types to another branch. */
    private val hints = HashMap<Int, List<Type>>()

    /** Notes what lambdas without types take, if every branch of [n] gives a lambda or nothing and those with types agree. */
    private fun alike(n: Int) {
        if (n in hints || !givesLambda(n)) return
        val lambdas = ArrayList<Int>()
        fun collect(e: Int): Boolean = e >= 0 && when (ast.kind(e)) {
            LAMBDA_EXPRESSION -> { lambdas.add(e); true }
            IF -> collect(ast.first(ast.child(e, THEN))) && ast.has(e, KW_ELSE) && collect(ast.first(ast.child(e, ELSE)))
            WHEN -> ast.children(e, WHEN_ENTRY).all { collect(ast.last(it)) }
            BLOCK, PARENTHESIZED -> collect(ast.last(e))
            NULL, THROW, RETURN, BREAK, CONTINUE -> true
            else -> false
        }
        if (!collect(n) || lambdas.size < 2) return
        fun list(l: Int) = ast.child(ast.child(l, FUNCTION_LITERAL), VALUE_PARAMETER_LIST)
        fun params(l: Int) = list(l).let { if (it < 0) emptyList() else ast.children(it, VALUE_PARAMETER) }
        val (typed, open) = lambdas.partition { l -> params(l).let { it.isNotEmpty() && it.all { p -> ast.has(p, TYPE_REFERENCE) } } }
        if (typed.isEmpty() || open.isEmpty()) return
        val types = typed.map { l -> params(l).map { written(ast.child(it, TYPE_REFERENCE)) } }.distinct().singleOrNull() ?: decline("lambdas with different parameters in the branches")
        for (l in open) {
            if (params(l).size != types.size && (types.size != 1 || list(l) >= 0 || ast.has(ast.child(l, FUNCTION_LITERAL), ARROW))) decline("lambdas with different parameters in the branches")
            hints[l] = types
        }
    }

    override fun branched(n: Int, wanted: Type): Expr = resolve(n, wanted, wanted.mentionsVar())

    /** Whether a call left its type to what is around it, and has nothing to say about it. */
    private fun unknown(e: Expr, lambdas: Int): Boolean = postponed.size == lambdas && infer.zonk(e.type).let { if (it is FlexType) it.lower else it }.let { it is VarType && infer.solve(it.v) == null }

    /** Whether only a literal says what a call gives, which is then a number that can still get another type. */
    private fun literal(e: Expr, lambdas: Int): Boolean = postponed.size == lambdas && infer.zonk(e.type).let { it is VarType && infer.fromLiterals(it.v) }

    /** Whether [full] has settled a type that only a literal told, or that has such an argument. */
    private var decided = false

    private fun fromLiterals(t: Type): Boolean = when (val z = infer.zonk(t)) {
        is VarType -> infer.fromLiterals(z.v)
        is ClassType -> z.args.any { it.variance != Variance.STAR && fromLiterals(it.type) }
        else -> false
    }

    /** The types in [t] that a literal can have. */
    private fun numbers(t: Type): Set<ClassSymbol> = when (t) {
        is ClassType -> if (t.symbol.id in integers || t.symbol.id in unsignedIntegers) setOf(t.symbol) else t.args.flatMapTo(HashSet()) { numbers(it.type) }
        is FlexType -> numbers(t.lower)
        else -> emptySet()
    }

    /** Marks a type that a part of an argument has from literals. */
    private fun guess(t: Type): Type = infer.zonk(t).let { if (it is ClassType && it.with(false).let { plain -> plain == Builtins.int || plain == Builtins.uint }) it.guessed() else t }

    /** Whether a call gives what its last lambda ends with, which is a lambda that has to know what is wanted of it. */
    private fun promisesLambda(e: Expr, lambdas: Int): Boolean =
        postponed.size == lambdas + 1 && infer.zonk(e.type).let { it is VarType && infer.solve(it.v) == null } && postponed.last().expr.node.let { n -> ast.kind(n) == LAMBDA_EXPRESSION && yieldsLambda(n) && !assignsBefore(n) }

    /** Whether the lambda [n] assigns anything by itself, and not only in the lambda that it ends with. */
    private fun assignsBefore(n: Int): Boolean {
        val names = assignedNames(ast, n)
        val last = ast.last(ast.child(ast.child(n, FUNCTION_LITERAL), BLOCK))
        return names.isNotEmpty() && (ast.kind(last) != LAMBDA_EXPRESSION || assignmentCount(ast, n) != assignmentCount(ast, last))
    }

    /** Resolves a whole expression, including the calls a dependent argument would leave open. With [part] a type that only the rest can tell stays open, and with [number] also one that only a literal tells. */
    fun full(n: Int, expected: Type?, part: Boolean = false, number: Boolean = false): Expr {
        if (branches(n)) alike(n)
        val vars = open.size
        val lambdas = postponed.size
        val loose = expected == null && !part && n == yielding
        if (loose) yielding = -1
        val e = resolve(n, expected, expected == null && (part || loose || branches(n)) || number && expected?.mentionsVar() == true)
        if (e is Qualifier) return settle(instance(e, true))
        if (e is Deferred) {
            val sam = interfaceOf(expected)
            e.actual = if (ast.kind(e.node) == CALLABLE_REFERENCE_EXPRESSION) if (sam != null) decline("type mismatch") else reference(e.node, expected) ?: decline("callable reference")
            else if (sam != null) {
                val made = lambda(e.node, sam.args.dropLast(1).map { it.type }, sam.ext, sam.contexts, sam.args.last().type, false, false, sam.symbol.lambdaKind)
                SamOrLambda(convertOrDecline(made, sam), infer.zonk(expected!!).with(false))
            } else {
                val shape = expected?.let { shape(it) }
                val target = shape ?: expected?.let { functionType(infer.zonk(it), null) }
                if (target != null && expected !== casting && (shape != null || target === expected?.classType && target.symbol is FunctionClass))
                    lambda(e.node, target.args.dropLast(1).map { if (it.variance == Variance.STAR) decline("star function") else it.type }, target.ext, target.contexts, target.args.last().type, false, false, target.symbol.lambdaKind)
                else lambda(e.node, hints[e.node], false, 0, null, false, false, null)
            }
            complete(vars, lambdas)
            return settle(e.actual!!)
        }
        if (part && unknown(e, lambdas) || number && literal(e, lambdas)) return e
        if (part) decided = fromLiterals(e.type)
        complete(vars, lambdas, loose)
        return if (loose && infer.zonk(e.type).mentionsVar()) e else settle(e)
    }

    /** The function type for the functional interface that is [expected] of a lambda which is no argument. A reference does not become one there. */
    private fun interfaceOf(expected: Type?): ClassType? = expected?.takeIf { it !== casting }?.let { infer.zonk(it) as? ClassType }?.let(::samType)

    private fun settle(e: Expr): Expr {
        val t = infer.zonk(e.type)
        capturing(e, t)
        e.type = infer.approximate(t, true)
        return e
    }

    private fun capturing(e: Expr, t: Type) {
        if (t is CapturedType && admitsNull(t)) e.captured = t
    }

    fun convertOrDecline(e: Expr, to: Type): Expr = convert(e, to) ?: decline("type mismatch")

    override fun convert(e: Expr, to: Type): Expr? = if (infer.sub(e.type, to)) e else null

    /** The type a declaration visible outside its class or file takes. An anonymous object shows only its supertype. */
    fun publicType(e: Expr, of: CallableSymbol): Type {
        val t = declared(inferredType(e))
        val inline = of is FunctionSymbol && of.isInline
        val local = generateSequence(of.owner) { it.outer }.any { it is SourceClass && it.home != null }
        if (!local && (of.visibility != Visibility.PRIVATE || inline) && of.visibility != Visibility.LOCAL) return denoted(t)
        // The class can mention the type parameters of the function, which mean nothing to its callers. One around the function cannot.
        if (of.typeParams.isNotEmpty() && generateSequence(of.owner) { it.outer }.none { it === t.classType?.symbol } && t.classType?.symbol.let { it is SourceClass && it.home != null }) {
            // Calls that go through the overridden function do not see the class.
            if (of !is FunctionSymbol || !of.isOverride && !addsNothing(t)) decline("local class as the type of a generic declaration")
            of.localResult = true
            return denoted(t)
        }
        return t
    }

    /** A declaration cannot have a type that nobody can write. Several types at once become what they have in common. */
    private fun declared(t: Type): Type = when (t) {
        is InterType -> declared(infer.common(t))
        is ClassType -> t.args.mapIndexed { i, a ->
            val takes = a.variance == Variance.IN || t.symbol.params[i].variance == Variance.IN
            // What several types compared to one another have in common is such a type again, without end.
            if (takes && a.type is InterType) contravariant(a.variance, a.type)
            else {
                val inner = if (a.variance == Variance.STAR) a.type else declared(a.type)
                if (inner === a.type) a else when {
                    takes -> decline("intersection type of a declaration")
                    a.variance == Variance.OUT || t.symbol.params[i].variance == Variance.OUT -> Arg(a.variance, inner)
                    else -> Arg(Variance.OUT, inner)
                }
            }
        }.let { args -> if (args.indices.all { args[it] === t.args[it] }) t else ClassType(t.symbol, args, t.nullable, t.ext, contexts = t.contexts) }
        is FlexType -> t.map { declared(it) }
        else -> t
    }

    /** What takes values of several types at once takes nothing that has a type of its own. K2 says so with `*` only for numbers. */
    private fun contravariant(variance: Variance, of: InterType): Arg {
        if (of.isImpossible) return Arg(Variance.STAR, Builtins.anyOrNull)
        return Arg(variance, of.taken)
    }

    /** Whether an anonymous object only overrides what its supertype has, so that a caller cannot tell the two types apart. */
    private fun addsNothing(t: Type): Boolean {
        val c = t.classType?.symbol as? SourceClass ?: return false
        if (!c.anonymous) return false
        val above = c.supertypes.filter { it.symbol !== Builtins.any.symbol }
        val parent = above.singleOrNull() ?: if (above.isEmpty()) Builtins.any else return false
        fun same(s: CallableSymbol, of: List<Member<out CallableSymbol>>): Boolean = of.any { m ->
            val o = m.symbol
            val subst = substOf(substOf(parent)(m.owner) as ClassType)
            val own = if (s is FunctionSymbol) s.result else (s as PropertySymbol).type
            o.visibility == s.visibility && s.typeParams.isEmpty() && own == subst(if (o is FunctionSymbol) o.result else (o as PropertySymbol).type) &&
                (if (s is FunctionSymbol) matches(s, Subst.NONE, o as FunctionSymbol, subst) && s.params.map { it.name } == o.params.map { it.name } && s.isOperator == o.isOperator && s.isInfix == o.isInfix
                else matchesProperty(s as PropertySymbol, Subst.NONE, o as PropertySymbol, subst) && s.isVar == o.isVar)
        }
        return c.allDeclaredFunctions.all { it.isOverride && same(it, parent.symbol.allFunctions(it.name)) } &&
            c.allDeclaredProperties.all { it.isOverride && same(it, parent.symbol.allProperties(it.name)) }
    }

    private fun denoted(t: Type): Type = when (t) {
        is ClassType -> {
            val c = t.symbol
            if (c is SourceClass && c.home != null) {
                val above = c.supertypes.filter { it.symbol !== Builtins.any.symbol }
                if (above.size > 1) decline("ambiguous type of an anonymous object")
                denoted(substOf(t)(above.singleOrNull() ?: Builtins.any)).with(t.nullable)
            } else {
                if (t.args.any { a -> a.variance != Variance.STAR && denoted(a.type) != a.type }) decline("anonymous object inside a type")
                t
            }
        }
        is FlexType -> t.map { denoted(it) }
        else -> t
    }

    /** The type a declaration takes from its initializer. */
    fun inferredType(e: Expr): Type {
        val t = infer.approximate(infer.zonk(e.type), true)
        if (t is LitType) return t.default()
        // The promise of a Java annotation is about the value, which is checked on its way into the declaration.
        return if (t is FlexType && t.lower === t.upper) t.lower else t
    }

    /** Whether the statement is the last of a lambda, directly or in a branch. */
    private fun endsLambda(n: Int): Boolean {
        var at = n
        while (true) {
            val up = ast.parent(at)
            when (ast.kind(up)) {
                BLOCK -> if (ast.last(up) != at) return false
                FUNCTION_LITERAL -> return true
                THEN, ELSE, IF, WHEN, WHEN_ENTRY, TRY, CATCH, LABELED_EXPRESSION, ANNOTATED_EXPRESSION, PARENTHESIZED -> Unit
                else -> return false
            }
            at = up
        }
    }

    /** Whether an argument that is known without its lambdas says what the call gives. */
    private fun givesResult(e: Expr): Boolean = e is Call && (e.fn.result as? ParamType)?.let { r ->
        e.fn.params.indices.any { i -> e.fn.params[i].type.let { it is ParamType && it.param === r.param } && e.args[i]?.real.let { it is Const || it is GetLocal || it is ThisRef || it is ObjectRef } }
    } == true

    /** Whether a call has the type [r] of its result from more than the lambdas that it takes. */
    private fun known(e: Call, r: ParamType): Boolean = e.fn.receiver?.mentions(r.param) == true ||
        e.fn.params.indices.any { i -> e.fn.params[i].type.let { it.classType?.symbol !is FunctionClass && it.mentions(r.param) && (it !is ParamType || e.args[i]?.type is VarType) } }

    /** Whether nothing but what a lambda gives determines the type, as for `let`. */
    private fun lambdaTells(e: Expr?): Boolean = when (val x = e?.real) {
        is Call -> {
            val lambdas = x.args.mapNotNull { it?.real as? LambdaExpr }
            (x.fn.result as? ParamType)?.let { it.param in x.fn.typeParams && !known(x, it) } == true && lambdas.isNotEmpty() && lambdas.all { l -> l.frame.body.let { it != null && early(it) } }
        }
        is Block -> lambdaTells(x.body.lastOrNull())
        is If -> (x.then is Const || lambdaTells(x.then)) && (x.otherwise is Const || lambdaTells(x.otherwise))
        else -> false
    }

    /** Whether what a lambda gives has its type before any lambda in it is resolved. */
    private fun early(e: Expr): Boolean = when (val x = e.real) {
        is Return -> x.value?.let(::early) == true
        is Block -> x.body.lastOrNull()?.let(::early) == true
        is Call -> x.args.none { it?.real is LambdaExpr } || lambdaTells(x)
        is Const, is GetLocal -> true
        else -> false
    }

    fun statement(n: Int): Expr {
        val unsolved = unsolved()
        val e = when (ast.kind(n)) {
            PROPERTY -> localProperty(n)
            DESTRUCTURING_DECLARATION -> destructuring(n)
            FUNCTION -> localFunction(n)
            CLASS -> localClass(n)
            OBJECT_DECLARATION -> decline("local object")
            FOR -> forLoop(n, null)
            WHILE, DO_WHILE -> whileLoop(n, null)
            BINARY_EXPRESSION -> {
                val op = ast.kind(ast.first(ast.child(n, OPERATION_REFERENCE)))
                if (op in assignments) assignment(n, op) else full(n, null)
            }
            IF, WHEN, TRY -> resolve(n, Builtins.unit, false, statement = true)
            ANNOTATED_EXPRESSION, LABELED_EXPRESSION -> {
                var inner = n
                while (ast.kind(inner) == ANNOTATED_EXPRESSION || ast.kind(inner) == LABELED_EXPRESSION) inner = ast.last(inner)
                when {
                    ast.kind(inner).let { it == IF || it == WHEN || it == TRY } -> resolve(n, Builtins.unit, false, statement = true)
                    ast.kind(n) == ANNOTATED_EXPRESSION && ast.kind(inner).let { it == FOR || it == WHILE || it == DO_WHILE } -> {
                        file.bodies.checkExpression(file, n, scope)
                        statement(ast.last(n))
                    }
                    ast.kind(inner) != BINARY_EXPRESSION || isExpression(inner) -> full(n, null)
                    else -> {
                        var around = n
                        while (around != inner) { if (ast.kind(around) == ANNOTATED_EXPRESSION) file.bodies.checkExpression(file, around, scope); around = ast.last(around) }
                        statement(inner)
                    }
                }
            }
            TYPEALIAS -> decline("local alias")
            else -> full(n, null)
        }
        // At the end of a lambda K2 tries Unit for such a type, unless it knows a better one by then.
        if (building(e.type)) (infer.zonk(e.type) as VarType).v.let { v -> if ((infer.solve(v) == null || v in unsolved && hasLambda(n) && !givesResult(e) && !lambdaTells(e)) && endsLambda(n)) decline("unused value in builder inference") }
        else if (e is Call && unsolved.any { infer.solve(it) != null } && hasLambda(n) && endsLambda(n)) (e.fn.result as? ParamType)?.let { r ->
            // The Unit that K2 tries for the result of `getOrPut` reaches the map before the lambda does.
            if (known(e, r)) decline("unused value in builder inference")
        }
        e.line = lineOf(n)
        return e
    }

    private fun hasLambda(n: Int): Boolean {
        if (ast.kind(n) == LAMBDA_EXPRESSION) return true
        ast.each(n) { if (hasLambda(it)) return true }
        return false
    }

    /** The block of a function with a [contract] starts with the call that states it, which is no code. */
    fun block(n: Int, expected: Type?, asValue: Boolean, dependent: Boolean = false, contract: Boolean = false): Expr =
        within(LocalScope(scope)) { statements(n, expected, asValue, dependent, contract) }

    private fun statements(n: Int, expected: Type?, asValue: Boolean, dependent: Boolean, contract: Boolean = false): Expr {
        val body = ArrayList<Expr>()
        var type: Type = Builtins.unit
        val last = ast.last(n)
        val stated = if (contract) contractCall(ast, n) else -1
        ast.each(n) { s ->
            if (s == stated) return@each
            // Dead statements are resolved like others. The value of a dead one says nothing about the type of the block.
            if (flow.dead && asValue && s == last && expected != Builtins.unit && (expected == null || dependent || expected.mentionsVar())) decline("unreachable value")
            val from = leaving.size
            if (asValue && s == last && isExpression(s)) {
                val e = value(s, expected, dependent)
                body.add(e.also { it.line = lineOf(s) })
                type = e.type
            } else if (ast.kind(s) == DESTRUCTURING_DECLARATION) {
                // Its variables belong to this block.
                (statement(s) as Block).body.mapTo(body) { Discard(it) }
            } else body.add(Discard(statement(s)))
            if (leaving.size > from && leaving.subList(from, leaving.size).any { always(it, s) }) flow = flow.end()
        }
        if (flow.dead && (!asValue || type == Builtins.unit)) {
            // The Unit of a call that never gives it is still not what the code around the block wants.
            if (asValue && expected != Builtins.unit) decline("unreachable value")
            type = Builtins.nothing
        }
        return Block(body, type).also { b -> body.lastOrNull()?.let { b.yes = it.yes; b.no = it.no } }
    }

    /** The lambdas that run exactly once and never come to their end, so that the statement around them does not either. */
    private val leaving = ArrayList<Int>()

    /** The other lambdas that run exactly once. */
    private val passed = HashSet<Int>()

    /** Notes that the lambda [n] never comes to its end. One around it does not either, which can have been resolved before if this is its value. */
    private fun leave(n: Int) {
        leaving.add(n)
        var s = n
        while (ast.kind(ast.parent(s)) in straight) s = ast.parent(s)
        val block = ast.parent(s)
        val around = ast.parent(ast.parent(block))
        if (ast.kind(block) == BLOCK && around in passed && ast.last(block) == s) leave(around)
    }

    /** Whether the statement [n] runs a lambda at [at] on every path. K2 thinks that the code behind a `finally` follows such a lambda. */
    private fun always(at: Int, n: Int): Boolean = generateSequence(at) { ast.parent(it) }.drop(1).takeWhile { it != n }.plus(n).all { ast.kind(it) in straight } &&
        generateSequence(n) { ast.parent(it) }.takeWhile { it >= 0 && ast.kind(it) != FUNCTION }.none { ast.kind(it) == TRY && ast.has(it, FINALLY) }

    /** An operand that can leave its type variables to the call around it. */
    private fun value(n: Int, expected: Type?, dependent: Boolean): Expr = if (!dependent) full(n, expected) else {
        val e = resolve(n, expected, true)
        if (e is Qualifier) instance(e, true) else if (e is Deferred) full(n, expected) else e
    }

    private fun isExpression(n: Int): Boolean = when (ast.kind(n)) {
        PROPERTY, DESTRUCTURING_DECLARATION, CLASS, OBJECT_DECLARATION, FOR, WHILE, DO_WHILE, TYPEALIAS -> false
        FUNCTION -> false
        BINARY_EXPRESSION -> ast.kind(ast.first(ast.child(n, OPERATION_REFERENCE))) !in assignments
        LABELED_EXPRESSION, ANNOTATED_EXPRESSION -> isExpression(ast.last(n))
        else -> true
    }

    private fun locals(): LocalScope = scope as LocalScope

    private fun define(l: Local) {
        l.owner = frame
        if (l.name == "_") return
        if (locals().variables.put(l.name, l) != null || l.name in locals().classes) decline("redeclaration")
    }

    fun parameter(name: String, type: Type, n: Int): Local = Local(name, type, false).also {
        it.owner = frame
        it.node = n
        if (name != "_") locals().variables[name] = it
    }

    /** The inline function whose body this is, which its callers copy. */
    private val inlined: CallableSymbol? get() = generateSequence(frame) { it.parent }.last().let { root -> root.symbol?.takeIf { it.isInline } ?: root.accessor }
    var guarded: Reach? = null

    /** The widest place [inlined] can be copied to: 0 in its file, 1 in the module, 2 anywhere. */
    private fun reach(): Int = limits().width

    /** The declarations that [inlined] is limited to, or that the code around a local class is. */
    private fun limits(): Reach = guarded ?: (inlined?.let { Reach(if (it.owner.let { c -> c is SourceClass && c.home != null }) 1 else minOf(2, reachOf(it)), effective(it)) } ?: Reach.FREE).also { guarded = it }

    private fun effective(s: CallableSymbol): Effective = effective(s.visibility, s.published, s.owner, Effective.CLASS)

    private fun effective(c: ClassSymbol): Effective = if (c is SourceClass && c.home != null) Effective.CLASS else effective(c.visibility, c.published, c.outer, if (c.outer == null) Effective.FILE else Effective.CLASS)

    private fun effective(v: Visibility, published: Boolean, owner: ClassSymbol?, hidden: Effective): Effective {
        val own = when (v) {
            Visibility.PUBLIC -> Effective.PUBLIC
            Visibility.INTERNAL -> if (published) Effective.PUBLIC else Effective.INTERNAL
            Visibility.PROTECTED -> Effective(2, false, setOfNotNull(owner))
            else -> hidden
        }
        return if (owner == null) own else own.within(effective(owner))
    }

    private fun reachOf(s: CallableSymbol): Int = reachOf(s.visibility, s.published, s.owner)

    private fun reachOf(c: ClassSymbol): Int = reachOf(c.visibility, c.published, c.outer)

    private fun reachOf(v: Visibility, published: Boolean, owner: ClassSymbol?): Int {
        val own = when (v) { Visibility.PUBLIC -> 3; Visibility.PROTECTED -> 2; Visibility.INTERNAL -> if (published) 3 else 1; else -> 0 }
        return if (owner == null) own else minOf(own, reachOf(owner))
    }

    /** Whether the code can see the member because it is in Kotlin code of this module or of a friend. */
    private fun fromKotlin(s: CallableSymbol) = s.origin == Origin.SOURCE || s.origin == Origin.KOTLIN && module.isOwn(s)

    /** Code copied elsewhere can only use what is visible there. */
    private fun copied(s: CallableSymbol, viaSuper: Boolean = false) {
        if (s.isInline && s.origin == Origin.SOURCE && reach() == 2 && reachOf(s) == 0) decline("private inline function in another inline function")
        if (s.visibility == Visibility.PROTECTED && !(viaSuper && s is FunctionSymbol && s.isConstructor) && reach() == 2 && inlined?.visibility != Visibility.PROTECTED) decline("protected member in an inline function")
        val widest = if (inlined?.visibility == Visibility.PROTECTED) 2 else 3
        if (reach() == 2 && !(viaSuper && s.visibility == Visibility.PROTECTED) && fromKotlin(s) && s.visibility != Visibility.LOCAL && generateSequence(s.owner) { it.outer }.none { it is SourceClass && it.home != null } && reachOf(s) < widest) decline("hidden declaration in a public inline function")
    }

    /** Remembers the file whose code goes into this one with a use of [s]. */
    private fun expand(s: CallableSymbol) {
        if (s.origin == Origin.SOURCE && (s.isInline || s is PropertySymbol && s.setterInline) && s.file !== file) file.expands.add(s.file!!)
    }

    /** An inline function of a local class cannot use the members of a private class, not even of the one around it. */
    private fun ofPrivate(s: CallableSymbol, dispatch: Expr?) {
        if (s.owner.let { it == null || it === Builtins.any.symbol } || generateSequence(inlined?.owner) { it.outer }.none { it is SourceClass && it.home != null }) return
        if (s.owner!!.visibility == Visibility.PRIVATE || dispatch != null && memberTypesOf(dispatch.type).any { it.symbol.visibility == Visibility.PRIVATE }) decline("member of a private class in an inline function of a local class")
    }

    /** The same for the setter, which can be less visible than its property. */
    private fun hiddenSetter(p: PropertySymbol) {
        if (p.setterVisibility != p.visibility && reach() == 2 && fromKotlin(p) && p.owner.let { it !is SourceClass || it.home == null } && reachOf(p.setterVisibility, p.published, p.owner) < 3) decline("hidden setter in a public inline function")
    }

    /**
     * K2 does not let an inline function that is neither public nor private use
     * what has an object without a name in its type, except such a variable or a
     * member of the object. It lets a public one.
     */
    private fun signature(types: List<Type>) {
        if (!limits().effective.partial) return
        fun nameless(t: Type): Boolean = when (val z = infer.zonk(t)) {
            is ClassType -> generateSequence(z.symbol) { it.outer }.any { it is SourceClass && it.home != null } || z.args.any { it.variance != Variance.STAR && nameless(it.type) }
            is FlexType -> nameless(z.lower) || nameless(z.upper)
            else -> false
        }
        if (types.any(::nameless)) decline("local type in what an internal inline function uses")
    }

    /** The same for a member that has its types from what it is called on. */
    private fun signature(dispatch: Expr?) = (dispatch?.let { infer.zonk(it.type) }?.classType)?.let { t -> signature(t.args.filter { it.variance != Variance.STAR }.map { it.type }) }

    private fun copied(t: Type) {
        /** Whether the code around makes the class, or it is part of another class that this code makes. */
        fun madeHere(c: SourceClass): Boolean {
            val around = generateSequence(frame) { it.parent }.toList()
            var home = c.home
            while (home != null) {
                val chain = generateSequence(home) { it.parent }.toList()
                if (chain[0] in around) return true
                home = (chain.last().owner as? SourceClass)?.let { k -> if (around.any { it.owner === k }) return true else k.home }
            }
            return false
        }
        when (t) {
            is ClassType -> {
                if (t.symbol is SourceClass && !madeHere(t.symbol) && reach() > 0 && reachOf(t.symbol).let { it == 0 || it < 3 && reach() == 2 })
                    decline("hidden type in an inline function")
                if (generateSequence(t.symbol) { it.outer }.none { it is SourceClass && it.home != null } && !effective(t.symbol).covers(limits().effective)) decline("type hidden from an inline function")
                for (a in t.args) if (a.variance != Variance.STAR) copied(a.type)
            }
            is FlexType -> copied(t.lower)
            else -> Unit
        }
    }

    private fun checkLocalModifiers(n: Int) {
        ast.each(ast.child(n, MODIFIER_LIST)) {
            if (ast.kind(it) != ANNOTATION_ENTRY && ast.kind(it) != KW_LATEINIT) decline("local modifier")
        }
        // Reflection shows the annotations of a delegated variable.
        if (file.bodies.checkVariable(file, n, scope).isNotEmpty() && ast.has(n, PROPERTY_DELEGATE)) decline("annotation of a delegated variable")
    }

    private fun localProperty(n: Int): Expr {
        checkLocalModifiers(n)
        if (ast.has(n, TYPE_PARAMETER_LIST) || ast.has(n, PROPERTY_ACCESSOR)) decline("local property form")
        val name = ast.name(n)
        val isVar = ast.has(n, KW_VAR)
        val typeNode = ast.child(n, TYPE_REFERENCE)
        if (typeNode in 0 until ast.child(n, IDENTIFIER)) decline("local extension property")
        val declared = if (typeNode >= 0) written(typeNode) else null
        if (ast.has(n, PROPERTY_DELEGATE)) return if (ast.modifier(n, KW_LATEINIT)) decline("lateinit variable") else localDelegate(n, name, isVar, declared)
        val init = ast.after(n, EQ)
        if (init < 0) {
            val l = Local(name, declared ?: decline("variable without a type"), isVar)
            l.node = n
            l.uninitialized = true
            l.lateinit = ast.modifier(n, KW_LATEINIT)
            if (l.lateinit && (!isVar || admitsNull(l.type) || l.type.classType?.symbol?.id in primitives || valueType(l.type) != null)) decline("lateinit variable")
            define(l)
            return SetLocal(l, Const(Undefined, l.type), declares = true)
        }
        if (ast.modifier(n, KW_LATEINIT)) decline("lateinit variable")
        val value = full(init, declared)
        // The smart cast of the initializer is a fact about the variable and not its type.
        val type = declared ?: if (smart(value)) (value as? GetLocal)?.local?.type ?: (value as GetProp).declared!! else inferredType(value)
        if (declared != null) convertOrDecline(value, declared)
        if (type.isClass("kotlin/Nothing") && declared == null && flow.dead) decline("unreachable code")
        val l = Local(name, type, isVar)
        l.node = n
        if (!isVar && declared == null && value !is Cast) l.alias = key(value)?.takeIf(Flow::fixed)
        define(l)
        // A declared type hides what the initializer is, except that a variable keeps the smart cast of a value.
        if (smart(value) && l.alias == null && (isVar || declared == null) && !(value is GetLocal && shifts(value.local))) learnAssigned(l, value)
        implies(l, value, if (isVar) declared == null && (value is GetLocal || value is GetProp) else declared == null || value !is GetLocal && value !is GetProp)
        return SetLocal(l, value, declares = true)
    }

    /** Keeps what the value of a variable will tell about the values it comes from. */
    private fun implies(l: Local, value: Expr, linked: Boolean) {
        val tells = !l.isVar && infer.zonk(value.type) == Builtins.boolean
        flow = flow.imply(l, Implied(
            value.yes?.takeIf { tells }?.since(flow).orEmpty(),
            value.no?.takeIf { tells }?.since(flow).orEmpty(),
            if (linked && admitsNull(l.type) && !(value is GetLocal && shifts(value.local))) nonNull(value, flow).since(flow) else emptyList(),
        ))
    }

    /** A type written in a body. */
    private fun written(n: Int): Type = typeAt(n).also { file.bodies.checkBounds(it) }

    /** The type that the code names at [n]. */
    private fun typeAt(n: Int): Type = module.typeOf(file, n, scope).also { if (limits().limited) copied(it) }

    private fun smart(e: Expr): Boolean = e is GetLocal && e.type != e.local.type || e is GetProp && e.declared != null && e.type != e.declared

    private fun learnAssigned(l: Local, value: Expr) {
        l.never = value.type.let { !it.nullable && it.isClass("kotlin/Nothing") }
        if (stable(l, read = false)) learnAssigned(l, l.type, value)
    }

    private fun learnAssigned(key: Any, declared: Type, value: Expr) {
        // The type that is asked of `a ?: b` is its type, but for null.
        val t = infer.zonk(value.type).let { if (value !is Block || !value.elvis) it else if (admitsNull(it)) declared else definite(declared) }
        if (t == Builtins.nothingOrNull) flow = flow.learn(Nulled(key), t)
        if (t is LitType) {
            // A literal has the type of the variable if that is a number type, also one with null.
            val known = declared.with(false)
            flow = flow.learn(key, if (known is ClassType && known.symbol.id in integers + unsignedIntegers) known else t.default())
            return
        }
        if (t is FlexType && declared is FlexType || t is ClassType && t.symbol === Builtins.nothing.symbol) return
        if (t != declared && infer.check { infer.sub(t, declared) }) flow = flow.learn(key, t)
    }

    private fun localDelegate(n: Int, name: String, isVar: Boolean, declared: Type?): Expr {
        val p = PropertySymbol(name)
        p.isVar = isVar
        p.file = file
        val (holder, getter) = delegate(ast.last(ast.child(n, PROPERTY_DELEGATE)), p, Const(null, Builtins.nothingOrNull), declared)
        val hidden = Local("$name\$delegate", holder.type, false)
        hidden.delegates = p
        define(hidden)
        val read = getter(GetLocal(hidden, hidden.type))
        if (declared != null) convertOrDecline(read, declared)
        val l = Local(name, declared ?: inferredType(read), isVar)
        l.owner = frame
        p.type = l.type
        // Both accessors have to be there, even if nothing uses the variable.
        if (isVar) delegateWrite(GetLocal(hidden, hidden.type), p, Const(null, Builtins.nothingOrNull), GetLocal(l, l.type))
        l.delegate = DelegateAccess(hidden, p)
        define(l)
        return SetLocal(hidden, holder, declares = true)
    }

    /** Resolves a delegate expression and its getValue for a receiver of type [on]. The returned function reads through a given holder. */
    fun delegate(n: Int, p: PropertySymbol, self: Expr, declared: Type?, on: Type = self.type): Pair<Expr, (Expr) -> Expr> {
        val vars = open.size
        val lambdas = postponed.size
        var holder = resolve(n, null, true).let { if (it is Deferred) full(n, null) else it }
        if (holder is Qualifier) holder = instance(holder)
        // `run { lazy { … } }` is what its lambda gives.
        val known = infer.zonk(holder.type).let { t -> if (t !is VarType) t else t.v.let { v -> v.equals.ifEmpty { v.lowers }.map { infer.zonk(it) }.distinct().singleOrNull() } ?: decline("delegate inference") }
        if (known is VarType || known.mentionsVar() && (ast.kind(n) == IF || ast.kind(n) == WHEN || ast.kind(n) == TRY)) decline("delegate inference")
        var asked = known.classType?.takeIf { it.mentionsVar() }
        if (asked != null) {
            // A provider stands for the delegate that it gives.
            val provider = members(asked, "provideDelegate") { c, m -> c.allFunctions(m) }.filter { it.first.isOperator }
            if (provider.isNotEmpty()) {
                val (provide, owner) = provider.singleOrNull()?.takeIf { (f, _) -> f.receiver == null && f.contexts == 0 && f.typeParams.isEmpty() && f.params.size == 2 } ?: decline("delegate inference")
                if (!infer.sub(on, substOf(owner)(provide.params[0].type))) decline("delegate inference")
                asked = substOf(owner)(provide.result) as? ClassType ?: decline("delegate inference")
            }
            // What the delegate asks of its receiver can determine its type arguments too.
            val (get, owner) = members(asked, "getValue") { c, m -> c.allFunctions(m) }.singleOrNull { it.first.receiver == null } ?: (null to null)
            if (get != null && get.params.size == 2 && get.typeParams.isEmpty()) {
                if (!infer.sub(on, substOf(owner!!)(get.params[0].type))) decline("delegate inference")
            }
        }
        // K2 asks an extension before it knows what a projection stands for.
        if (asked != null && asked.args.any { it.variance == Variance.IN || it.variance == Variance.OUT } && members(asked, "getValue") { c, m -> c.allFunctions(m) }.isEmpty()) decline("delegate inference")
        if (declared != null && infer.zonk(holder.type).mentionsVar()) {
            // The declared type can determine the delegate's own type arguments, as in `by lazy { null }`.
            val lazy = asked
            if (lazy != null && lazy.symbol.id == "kotlin/Lazy") infer.sub(lazy.args[0].type, declared)
            else {
                val open = variables(infer.zonk(holder.type)).any { infer.solve(it) == null }
                val (get, owner) = lazy?.let { t -> members(t, "getValue") { c, m -> c.allFunctions(m) } }?.singleOrNull { it.first.receiver == null && it.first.typeParams.isEmpty() } ?: if (open || !p.isVar && lazy != null && members(lazy, "getValue") { c, m -> c.allFunctions(m) }.isEmpty()) lazy?.let { extensionAccessor("getValue", 2, holder, it, on) } ?: decline("delegate inference") else (null to null)
                if (get != null) infer.sub((if (get.receiver == null) substOf(owner!!) else Subst.of(get.typeParams, owner!!.args.map { it.type }))(get.result), declared)
                // A setter asks the same when it is an extension.
                if (p.isVar && lazy != null && lazy.args.all { it.variance == Variance.INV } && (get == null || get.receiver != null) && members(lazy, "setValue") { c, m -> c.allFunctions(m) }.isEmpty())
                    extensionAccessor("setValue", 3, holder, lazy, on)?.let { (set, o) -> infer.sub(declared, Subst.of(set.typeParams, o.args.map { it.type })(set.params.last().type)) }
                if (get != null && get.receiver == null && p.isVar) members(lazy!!, "setValue") { c, m -> c.allFunctions(m) }.singleOrNull { it.first.receiver == null }?.let { (set, o) -> infer.sub(declared, substOf(o)(set.params.last().type)) }
            }
        }
        complete(vars, lambdas)
        settle(holder)
        val ref = PropertyRef(p, null, library.classOrNull("kotlin/reflect/KProperty")!!.let { ClassType(it, listOf(Arg(Variance.STAR, Builtins.anyOrNull)), false) })
        val provided = tryOperator("provideDelegate", holder, listOf(self, ref))
        if (provided != null) holder = provided
        return holder to { h -> delegateRead(h, self, ref, declared) }
    }

    /** The extension [name] that suits a delegate whose type arguments are open, and a type with the values of its type parameters. */
    private fun extensionAccessor(name: String, inputs: Int, holder: Expr, asked: ClassType, on: Type): Pair<FunctionSymbol, ClassType>? {
        for (level in extensionLevels(name, holder)) {
            val fits = level.map { it.fn }.filter { f -> f.isOperator && f.contexts == 0 && f.params.size == inputs && f.receiver?.classType?.let { asked.symbol.ancestry.containsKey(it.symbol) } == true }
            if (fits.isEmpty()) continue
            val f = fits.singleOrNull() ?: decline("delegate inference")
            val vars = f.typeParams.map { InferVar(it, f) }
            val subst = Subst.of(f.typeParams, vars.map { it.type })
            if (!infer.sub(asked, subst(f.receiver!!)) || !infer.sub(on, subst(f.params[0].type))) decline("delegate inference")
            return f to ClassType(asked.symbol, vars.map { Arg(Variance.INV, it.type) }, false)
        }
        return null
    }

    fun delegateRead(holder: Expr, p: PropertySymbol, self: Expr): Expr = delegateRead(holder, self, PropertyRef(p, null, kProperty()), p.declaredType)

    /** A `getValue` that can give any type gives the one that the property declares. */
    private fun delegateRead(holder: Expr, self: Expr, ref: Expr, declared: Type?): Expr {
        val vars = open.size
        val lambdas = postponed.size
        val read = tryOperator("getValue", holder, listOf(self, ref), vars, lambdas, declared) ?: decline("delegate without getValue")
        return settle(read)
    }

    fun delegateWrite(holder: Expr, p: PropertySymbol, self: Expr, value: Expr): Expr =
        tryOperator("setValue", holder, listOf(self, PropertyRef(p, null, kProperty()), value)) ?: decline("delegate without setValue")

    private fun kProperty(): Type = ClassType(library.classOrNull("kotlin/reflect/KProperty")!!, listOf(Arg(Variance.STAR, Builtins.anyOrNull)), false)

    private fun destructuring(n: Int): Expr {
        if (ast.has(n, MODIFIER_LIST)) decline("destructuring modifier")
        val value = full(ast.last(n), null)
        val holder = Local("\$destruct", inferredType(value), false)
        holder.owner = frame
        val body = ArrayList<Expr>()
        body.add(SetLocal(holder, value, declares = true))
        components(n, holder, ast.has(n, KW_VAR), body)
        return Block(body, Builtins.unit)
    }

    /** The bracket that opens the names of a destructuring declaration. */
    private fun opener(n: Int): Char {
        var at = ast.start(n)
        while (ast.text[at] != '(' && ast.text[at] != '[') at = when {
            ast.text.startsWith("//", at) -> ast.text.indexOf('\n', at)
            ast.text.startsWith("/*", at) -> decline("comment in a destructuring declaration")
            else -> at + 1
        }
        return ast.text[at]
    }

    private fun components(n: Int, holder: Local, isVar: Boolean, body: MutableList<Expr>) {
        var i = 0
        val entries = ast.children(n, DESTRUCTURING_DECLARATION_ENTRY)
        // `(val a, val b)` takes the properties of these names. `val [a, b]` and `[val a, val b]` go by position, and so does `val (a, b)` unless an option says otherwise.
        val full = entries.any { ast.has(it, KW_VAL) || ast.has(it, KW_VAR) }
        val named = (full || module.options.destructuresByName) && opener(n) == '('
        for (entry in entries) {
            i++
            if (full != (ast.has(entry, KW_VAL) || ast.has(entry, KW_VAR)) || full && (ast.has(n, KW_VAL) || ast.has(n, KW_VAR)) || !named && ast.has(entry, EQ) || ast.has(entry, MODIFIER_LIST)) decline("destructuring form")
            val name = ast.name(entry)
            val unused = name == "_" && ast.raw(ast.child(entry, IDENTIFIER)) == "_"
            if (unused && named && !ast.has(entry, EQ)) decline("destructuring form")
            val from = GetLocal(holder, holder.type)
            val source = if (ast.has(entry, EQ)) ast.last(entry).also { if (ast.kind(it) != REFERENCE_EXPRESSION) decline("destructuring form") } else entry
            val typeNode = ast.child(entry, TYPE_REFERENCE)
            val declared = if (typeNode >= 0) typeAt(typeNode) else null
            val value = if (named) selectName(from, ast.name(source)) else tryOperator("component$i", from, emptyList(), expected = declared) ?: decline("missing component")
            val type = declared ?: inferredType(value)
            convertOrDecline(value, type)
            // Nothing calls the component, but the call has to be valid.
            if (unused && !named) {
                if ((value.real as? Call)?.fn?.isSuspend == true) decline("unused suspend component")
                continue
            }
            // A name that the entry gives is read even though nothing takes the value.
            if (unused) { body.add(Discard(value)); continue }
            val l = Local(name, type, isVar || ast.has(entry, KW_VAR))
            define(l)
            body.add(SetLocal(l, value, declares = true).also { it.line = ast.line(ast.start(entry)) })
        }
    }

    // ---- local declarations ----

    private fun localFunction(n: Int): Expr {
        if (ast.child(n, IDENTIFIER) < 0) decline("anonymous function statement")
        val f = module.function(file, n, null, scope)
        if (f.isInline) decline("local function modifier")
        if (inlined != null) decline("local function in an inline function")
        if (!ast.has(n, BLOCK) && !ast.has(n, EQ)) decline("function without a body")
        file.bodies.checkLocal(f)
        f.visibility = Visibility.LOCAL
        val inner = Frame(frame, frame.owner, f.name)
        inner.symbol = f
        inner.isLocalFunction = true
        inner.suspends = f.isSuspend
        inner.label = f.name
        f.frame = inner
        inner.closure = n
        val list = locals().functions.getOrPut(f.name) { ArrayList(1) }
        if (list.any { (it.contexts > 0 || f.contexts > 0) && it.params.size - it.contexts == f.params.size - f.contexts && (it.receiver == null) == (f.receiver == null) }) decline("overload with context parameters")
        if (list.any { overrides(it, Subst.NONE, f, Subst.NONE) } || locals().classes[f.name]?.let { c -> c.constructors.any { overrides(it, Subst.NONE, f, Subst.NONE) } } == true) decline("conflicting overloads")
        list.add(f)
        val declaredResult = ast.has(n, COLON) && ast.kind(ast.next(ast.child(n, COLON))) == TYPE_REFERENCE || ast.has(n, BLOCK)
        if (!declaredResult) f.infer { decline("recursive result type") }
        val saved = flow
        flow = inClosure(n)
        val body = nested(inner) { functionBody(f, n, inner) }
        if (!declaredResult) {
            if (body == Builtins.nothing) decline("function of type Nothing")
            f.result = body
        }
        flow = saved
        return DeclareFunction(f)
    }

    private inline fun <T> nested(f: Frame, block: () -> T): T {
        val savedFrame = frame
        val savedLoops = ArrayList(loops)
        frame = f
        try { return block() } finally {
            frame = savedFrame
            loops.clear()
            loops.addAll(savedLoops)
        }
    }

    /** What the body of a function sees around its parameters. */
    private fun functionScope(f: FunctionSymbol, into: Frame): Scope {
        var inner = if (into.isLocalFunction && f.typeParams.isNotEmpty()) ParamScope(f.typeParams, scope) else scope
        into.params = emptyList()
        if (f.receiver != null) {
            val self = Local("\$this\$${f.name}", f.receiver!!, false)
            self.owner = into
            into.receiver = self
            inner = ReceiverScope(self, f.name, inner)
        }
        into.contexts = f.contexts
        if (f.contexts > 0) inner = ContextScope(f.params.take(f.contexts).map { p -> Local(p.name, p.type, false).also { it.owner = into; it.node = p.node } }, inner)
        return inner
    }

    /** Resolves the statement [n] that states the contract of a function. */
    fun contract(f: FunctionSymbol, n: Int, into: Frame): Expr {
        val inner = functionScope(f, into)
        val contexts = (inner as? ContextScope)?.locals.orEmpty()
        into.params = f.params.mapIndexed { i, p -> contexts.getOrNull(i) ?: Local(p.name, p.type, false).also { it.owner = into; it.node = p.node } }
        return within(LocalScope(inner)) {
            for ((i, l) in into.params.withIndex()) if (i >= contexts.size || l.name != "_") locals().variables[l.name] = l
            contract(n)
        }
    }

    fun contract(n: Int): Expr {
        stating = true
        return full(n, null)
    }

    /** Set in a contract, whose lambda never becomes a class. */
    private var stating = false

    /** Resolves parameters, defaults and body of a function into its frame, or its body is only the function that it [calls]. Returns the result type. */
    fun functionBody(f: FunctionSymbol, n: Int, into: Frame, calls: FunctionSymbol? = null): Type {
        val inner = functionScope(f, into)
        val contexts = (inner as? ContextScope)?.locals.orEmpty()
        if (f.contexts > 0) contextual = true
        return within(LocalScope(inner)) {
            val list = ArrayList<Local>()
            ahead(f, locals())
            for ((i, p) in f.params.withIndex()) {
                val l = contexts.getOrNull(i) ?: Local(p.name, p.type, false)
                l.owner = into
                l.node = p.node
                l.inlineable = f.isInline && !p.noinline && p.type.classType?.symbol is FunctionClass && !p.type.nullable
                p.local = l
                l.param = p
                list.add(l)
                if (p.default) {
                    if (f.isOverride) decline("default in an override")
                    val value = default(p, i)
                    if (l.inlineable && (value.real.let { it !is LambdaExpr && !(it is FunctionRef && it.bound == null) } || l.type.classType?.symbol?.isSuspendFunction == true)) decline("default of an inline parameter")
                    into.defaults[l] = value
                }
                if (i >= contexts.size || p.name != "_") locals().variables[p.name] = l
            }
            into.params = list
            if (calls != null) {
                into.result = f.result
                val call = Call(calls, ThisRef(f.owner!!, f.owner!!.self), into.receiver?.let { GetLocal(it, it.type) }, Array(list.size) { GetLocal(list[it], list[it].type) }, f.result, f.typeParams.map { it.type })
                call.paramTypes = f.params.map { it.type }
                into.body = if (f.result == Builtins.unit) Block(listOf(call), Builtins.unit) else Return(into, call)
                return@within f.result
            }
            val block = ast.child(n, BLOCK)
            val expression = ast.after(n, EQ)
            val declared = f.inferred
            if (block >= 0) {
                into.result = f.result
                into.body = block(block, null, false, contract = f.contract != null)
                into.end = ast.line(ast.end(block) - 1)
                if (!flow.dead && f.result != Builtins.unit) decline("missing return")
                f.result
            } else if (expression >= 0) {
                if (declared) into.result = f.result
                val e = full(expression, if (declared) f.result else null)
                val result = if (declared) f.result else if (into.isLocalFunction || f.visibility == Visibility.LOCAL) inferredType(e) else publicType(e, f)
                convertOrDecline(e, result)
                into.result = result
                into.body = if (result == Builtins.unit && e.type != Builtins.unit) Block(listOf(Discard(e)), Builtins.unit) else Return(into, e).also { it.line = ast.line(ast.end(expression)) }
                result
            } else f.result
        }
    }

    private fun localClass(n: Int): Expr {
        if (inlined != null) decline("local class in an inline function")
        val name = ast.name(n)
        val c = file.bodies.localClass(n, name, scope, frame)
        if (locals().classes.put(name, c) != null || name in locals().variables || locals().functions[name].orEmpty().any { f -> c.constructors.any { overrides(it, Subst.NONE, f, Subst.NONE) } }) decline("redeclaration")
        file.bodies.resolveLocal(c, inClosure(c.node), around, pendingHere(), limits())
        exposed(c)
        return DeclareClass(c)
    }

    /** Checks what a class in the code of an inline function shows, which goes where that code goes. */
    private fun exposed(c: SourceClass) {
        if (!limits().limited) return
        fun shown(t: Type?) { if (t != null && generateSequence(t.classType?.symbol) { it.outer }.none { it is SourceClass && it.home != null }) copied(t) }
        for (k in c.within) {
            k.supertypes.forEach { shown(it) }
            for (f in k.constructors + k.allDeclaredFunctions) { shown(f.receiver); f.params.forEach { shown(it.type) }; shown(f.result) }
            for (p in k.allDeclaredProperties) { shown(p.receiver); shown(p.type) }
        }
    }

    private fun objectLiteral(n: Int): Expr {
        val node = ast.child(n, OBJECT_DECLARATION)
        val c = file.bodies.localClass(node, "", scope, frame)
        file.bodies.resolveLocal(c, inClosure(c.node), around, pendingHere(), limits())
        exposed(c)
        val type = c.supertypes.let { list -> val named = list.filter { it.symbol !== Builtins.any.symbol }; if (named.size == 1 && c.memberNames.all { m -> named[0].symbol.ancestry.keys.any { m in it.memberNames } }) named[0] else c.plain(false) }
        return New(c.constructors.single(), null, emptyArray(), type).also { it.type = c.plain(false) }
    }

    // ---- loops and jumps ----

    private fun conditionOf(n: Int): Expr {
        val e = full(ast.last(ast.child(n, CONDITION)), Builtins.boolean)
        return convertOrDecline(e, Builtins.boolean)
    }

    private fun whileLoop(n: Int, label: String?): Expr {
        val changed = assignedNames(ast, n)
        flow = flow.forgetNames(changed)
        val before = flow
        val body = ast.child(n, BODY)
        if (ast.kind(n) == WHILE) {
            val condition = conditionOf(n)
            val loop = Loop(condition, label, false)
            loop.frame = frame
            val exit = condition.no ?: flow
            if ((exit.touched - before.touched).any { assignedOnce(it, before) }) decline("value assigned in the condition of a loop")
            flow = condition.yes ?: flow
            loops.add(loop)
            loop.body = loopBody(body)
            loops.removeLast()
            checkLoopAssignments(before, loop)
            val endless = condition is Const && condition.value == true
            // What the body finds out says nothing about the unreachable code behind an endless loop.
            flow = if (endless) (if (loop.broken == null) exit.reassigned(flow).end() else loop.broken!!) else exit.join(loop.broken)
            return loop
        }
        val loop = Loop(null, label, true)
        loop.frame = frame
        loops.add(loop)
        val block = if (body < 0) -1 else ast.first(body)
        val entry = flow
        var again = flow
        val inner = LocalScope(scope)
        within(inner) {
            // The condition sees the variables of the body.
            loop.body = if (block >= 0 && ast.kind(block) == BLOCK) statements(block, null, false, false) else if (block >= 0) Discard(statement(block)) else Block(emptyList(), Builtins.unit)
            flow = loop.continued?.let { flow.join(it) } ?: flow
            if (loop.continued != null) {
                val at = ast.child(n, CONDITION)
                for (i in at until ast.next(at)) if (ast.kind(i) == REFERENCE_EXPRESSION && ast.name(i) in inner.variables) decline("condition after a jump past a variable")
            }
            val reached = !flow.dead
            val condition = conditionOf(n)
            loop.test = condition
            again = (condition.yes ?: flow).let { if (reached) it.alive() else it }
            flow = (condition.no ?: flow).join(loop.broken)
            if (condition is Const && condition.value == true) flow = loop.broken ?: flow.end()
        }
        loops.removeLast()
        // K2 knows of no other condition that it never holds.
        if (ast.raw(ast.child(n, CONDITION)).trim() != "false") checkLoopAssignments(entry, null, again)
        return loop
    }

    private fun Flow.join(other: Flow?): Flow = if (other == null) this else join(other, ::shared)

    /** What a value of one of two types is in any case. A class that is out of sight here does not count. */
    private fun shared(a: List<Type>, b: List<Type>): List<Type> {
        val t = infer.joinChecked(listOf(a, b).map { if (it.size == 1) it[0] else InterType(it) })
        val parts = if (t is InterType) t.parts else listOf(t)
        return if (parts.all { p -> memberTypes(p).all { module.visible(it.symbol, scope, file) } }) parts.filter { it != Builtins.anyOrNull } else emptyList()
    }

    /** Refuses an outer value that is assigned on the way from the start of a loop to its next turn. The body ends with the flow [end]. */
    private fun checkLoopAssignments(before: Flow, loop: Loop?, end: Flow = flow) {
        val next = (if (end.dead) emptySet() else end.touched) + loop?.continued?.touched.orEmpty()
        if ((next - before.touched).any { assignedOnce(it, before) }) decline("value assigned in a loop")
    }

    /** Whether a loop that assigns the variable or property on each turn would do it more often than allowed. */
    private fun assignedOnce(key: Any, before: Flow): Boolean =
        key is Local && !key.isVar && key.owner === frame && !declaredInside(key, before) || key is PropertySymbol && !key.isVar && key.owner === constructing

    private fun declaredInside(l: Local, before: Flow): Boolean = l !in outerUninitialized
    private val outerUninitialized: Set<Local> get() {
        val result = HashSet<Local>()
        var s: Scope? = scope
        while (s != null) {
            if (s is LocalScope) s.variables.values.filterTo(result) { it.uninitialized }
            s = s.parent
        }
        return result
    }

    private fun loopBody(body: Int): Expr {
        val inner = if (body < 0) -1 else ast.first(body)
        if (inner < 0) return Block(emptyList(), Builtins.unit)
        return if (ast.kind(inner) == BLOCK) block(inner, null, false) else within(LocalScope(scope)) { Discard(statement(inner)) }
    }

    private fun forLoop(n: Int, label: String?): Expr = within(LocalScope(scope)) {
        val range = ast.last(ast.child(n, LOOP_RANGE))
        val out = ArrayList<Expr>()
        val parameter = ast.child(n, VALUE_PARAMETER)
        val body = ast.child(n, BODY)
        fun local(name: String, type: Type) = Local(name, type, true).also { it.owner = frame }
        fun get(l: Local) = GetLocal(l, l.type)
        val bounds = bounds(range)
        val counted = bounds?.takeIf { it.source == null && it.first.type == it.last.type && it.first.type.symbol!!.id in counters }
        val source = when {
            counted != null -> null
            bounds != null -> bounds.source ?: settle(tryOperator("rangeTo", bounds.first, listOf(bounds.last)) ?: decline("missing operator"))
            else -> receiver(full(range, null))
        }
        val changed = assignedNames(ast, n)
        val loop = Loop(null, label, false)
        loop.frame = frame
        val element: Expr
        if (counted != null) {
            val step = counted.step
            val type = counted.first.type
            val i = local("\$i", type)
            val end = Local("\$end", type, false).also { it.owner = frame }
            out.add(SetLocal(i, counted.first, declares = true))
            out.add(SetLocal(end, counted.last, declares = true))
            element = get(i)
            loop.step = Block(listOf(
                If(Equals(get(i), get(end), false, false), Jump(loop, false), null, Builtins.unit),
                SetLocal(i, Step(get(i), step)),
            ), Builtins.unit)
            out.add(If(Compare(if (step > 0) LTEQ else GTEQ, get(i), get(end)), loop, null, Builtins.unit))
        } else {
            val t = inferredType(source!!)
            val holder = Local("\$range", t, false).also { it.owner = frame }
            val array = memberTypes(t).firstOrNull { it.symbol.id == "kotlin/Array" || it.symbol.id in primitiveArrays }
            if (array != null && !admitsNull(t)) {
                val i = local("\$i", Builtins.int)
                val size = Local("\$size", Builtins.int, false).also { it.owner = frame }
                out.add(SetLocal(holder, source, declares = true))
                out.add(SetLocal(size, readMember("size", get(holder)), declares = true))
                out.add(SetLocal(i, Const(0, Builtins.int), declares = true))
                loop.condition0 = Compare(LT, get(i), get(size))
                element = tryOperator("get", get(holder), listOf(get(i)))!!
                loop.step = SetLocal(i, Step(get(i), 1))
            } else {
                val iterator = tryOperator("iterator", source, emptyList()) ?: decline("not iterable")
                val it = Local("\$iterator", inferredType(iterator), false).also { l -> l.owner = frame }
                out.add(SetLocal(it, iterator, declares = true))
                loop.condition0 = tryOperator("hasNext", get(it), emptyList())?.let { c -> convertOrDecline(c, Builtins.boolean) } ?: decline("iterator")
                element = tryOperator("next", get(it), emptyList()) ?: decline("iterator")
            }
            out.add(loop)
        }
        flow = flow.forgetNames(changed)
        val before = flow
        loops.add(loop)
        loop.body = within(LocalScope(scope)) {
            val inside = ArrayList<Expr>()
            val names = ast.child(parameter, DESTRUCTURING_DECLARATION)
            val typeNode = ast.child(parameter, TYPE_REFERENCE)
            if (ast.has(parameter, KW_VAL) || ast.has(parameter, KW_VAR)) decline("loop parameter with val or var")
            ast.each(ast.child(parameter, MODIFIER_LIST)) { if (ast.kind(it) != ANNOTATION_ENTRY || annotationName(ast, it) != "Suppress") decline("loop parameter modifier") }
            if (names >= 0) {
                val holder = Local("\$destruct", inferredType(element), false).also { it.owner = frame }
                inside.add(SetLocal(holder, element, declares = true))
                components(names, holder, false, inside)
            } else {
                val declared = if (typeNode >= 0) typeAt(typeNode) else inferredType(element)
                convertOrDecline(element, declared)
                val l = Local(ast.name(parameter), declared, false)
                define(l)
                inside.add(SetLocal(l, element, declares = true))
            }
            inside.add(loopBody(body))
            Block(inside, Builtins.unit)
        }
        loops.removeLast()
        checkLoopAssignments(before, loop)
        flow = before.join(loop.broken)
        for (e in out) if (e.line == 0) e.line = ast.line(ast.start(n))
        Block(out, Builtins.unit)
    }

    /** Bounds and direction of a loop that needs no range object. */
    private fun bounds(n: Int): Bounds? {
        if (ast.kind(n) != BINARY_EXPRESSION) return null
        val op = ast.child(n, OPERATION_REFERENCE)
        val name = ast.name(op)
        val kind = ast.kind(ast.first(op))
        val down = kind == IDENTIFIER && name == "downTo"
        if (kind != RANGE && !down) return null
        val a = full(ast.first(n), null)
        val b = full(ast.last(n), null)
        val left = inferredType(a)
        val right = inferredType(b)
        if (down) {
            // Only the function of the library for two numbers of one kind is known to need no object.
            val args = listOf(CallArg(null, false, b))
            val levels = levels(name, a)
            val applied = choose(Levels { take -> levels.each { level -> give(level.filter { it.fn.isInfix && !it.invoke }, take) } }, args, null, null) ?: decline("unresolved downTo")
            if (applied.candidate.fn.pack != "kotlin/ranges" || left != right || left.symbol?.id !in counters) return Bounds(a, b, -1, settle(finish(applied, args, null, false, open.size, postponed.size, null)))
        }
        a.type = left
        b.type = right
        return Bounds(a, b, if (down) -1 else 1, null)
    }

    /** What a loop counts from, to and by, or the object that it goes through. */
    private class Bounds(val first: Expr, val last: Expr, val step: Int, val source: Expr?)

    private fun jump(n: Int): Expr {
        val next = ast.kind(n) == CONTINUE
        val label = label(n)
        val loop = (if (label == null) loops.lastOrNull() else loops.lastOrNull { it.label == label }) ?: decline("jump outside a loop")
        passes(loop.frame, "jump out of a lambda")
        if (flow.dead && !next) loop.left = true
        if (next) loop.continued = flow.join(loop.continued) else loop.broken = flow.join(loop.broken)
        flow = flow.end()
        return Jump(loop, next)
    }

    /** Every lambda on the way out to the code of [target] has to be inlined, or the jump has nowhere to go. */
    private fun passes(target: Frame?, problem: String) {
        var f: Frame? = frame
        while (f !== target) {
            if (f == null || !f.inlined) decline(problem)
            f.returnsOut = true
            f = f.parent
        }
    }

    private fun label(n: Int): String? {
        val q = ast.child(n, LABEL_QUALIFIER)
        return if (q < 0) null else ast.name(ast.child(q, LABEL))
    }

    private fun returned(n: Int): Expr {
        val label = label(n)
        var target: Frame? = frame
        if (label == null) while (target != null && target.isLambda && !target.isAnonymousFunction) target = target.parent
        else while (target != null && target.label != label) target = if (target.boundary) null else target.parent
        if (target == null || target.result == null && !target.isLambda || target.noReturn) decline("return target")
        passes(target, "return from a lambda that is not inlined")
        val operand = ast.last(n).let { if (it >= 0 && ast.kind(it) != LABEL_QUALIFIER) it else -1 }
        val expected = target.result
        if (operand < 0) target.bare = true
        val before = builds
        val value = when {
            target.isLambda && expected == null && flow.dead -> decline("unreachable value")
            operand >= 0 && target.isLambda && expected == null -> unsettled(operand, null, target).also { target.returned.add(it.type) }
            operand >= 0 && target.isLambda && infer.zonk(expected!!).mentionsVar() -> unsettled(operand, expected, target).also {
                // What is still open can follow from the other results.
                if (!infer.takes(expected, it.type)) decline("type mismatch")
            }
            operand >= 0 -> convertOrDecline(full(operand, expected), expected!!)
            expected == null -> { target.returned.add(Builtins.unit); null }
            expected == Builtins.unit || infer.zonk(expected).let { it is VarType && infer.sub(Builtins.unit, it) } -> null
            else -> decline("return without a value")
        }
        // K2 settles the result of such a lambda before the body of the builder.
        if (builds != before && target.isLambda && (expected == null || expected.mentionsVar()) && ast.parent(n).let { ast.kind(it) != BLOCK || ast.last(it) != n || ast.kind(ast.parent(it)) != FUNCTION_LITERAL }) decline("return of a builder call")
        if (operand >= 0) target.explicit.add(value!!.type)
        target.exit = flow.join(target.exit)
        flow = flow.end()
        return Return(target, value)
    }

    /** Resolves what a lambda returns early. The type can still depend on its other results. */
    private fun unsettled(n: Int, expected: Type?, f: Frame): Expr {
        for (i in n until ast.next(n)) if (ast.kind(i) == LAMBDA_EXPRESSION || ast.kind(i) == CALLABLE_REFERENCE_EXPRESSION) return full(n, expected)
        val vars = open.size
        val lambdas = postponed.size
        val e = resolve(n, expected, true)
        if (postponed.size != lambdas) decline("open lambda in an early result")
        val mine = open.subList(vars, open.size)
        f.held.addAll(mine)
        mine.clear()
        return if (e is Qualifier) settle(instance(e, true)) else e
    }

    // ---- assignment ----

    private fun assignment(n: Int, op: Int): Expr {
        var target = ast.first(n)
        while (true) {
            when (ast.kind(target)) {
                PARENTHESIZED, LABELED_EXPRESSION -> Unit
                ANNOTATED_EXPRESSION -> file.bodies.checkExpression(file, target, scope)
                else -> break
            }
            target = ast.last(target)
        }
        val right = ast.last(n)
        val safe = if (ast.kind(target) == SAFE_ACCESS_EXPRESSION) target else safeBase(target)
        if (safe >= 0 && (op != EQ || safe == target) && target != ast.first(n)) decline("assignment to a safe call in parentheses")
        fun change() = if (op == EQ) assign(target, right) else compound(target, binaryNames.getValue(op), right)
        return if (safe == target) assignSafely(target, op, right) else if (safe >= 0) underSafe(safe) { change() } else change()
    }

    private fun compound(target: Int, name: String, right: Int): Expr = when (ast.kind(target)) {
        ARRAY_ACCESS_EXPRESSION -> {
            val out = ArrayList<Expr>()
            val base = temp(full(ast.first(target), null), out)
            val indices = indices(target).map { temp(full(it, null), out) }
            val old = tryOperator("get", base, indices) ?: decline("missing get")
            settle(old)
            if (building(old.type)) decline("compound assignment in builder inference")
            // The first call decides what a literal is, also for the second.
            for ((i, e) in indices.withIndex()) (e.type as? LitType)?.let { lit -> e.type = (old.real as Call).fn.params[i].type.takeIf { it.classType?.symbol?.id in integers } ?: lit.default() }
            val vars = open.size
            val lambdas = postponed.size
            val value = argument(right)
            tryOperator(name + "Assign", old, listOf(value), vars, lambdas)?.let { if (setFits(name, old, value, base, indices)) decline("ambiguous compound assignment"); out.add(it); return Block(out, Builtins.unit) }
            val new = tryOperator(name, old, listOf(value), vars, lambdas) ?: decline("missing operator")
            out.add(tryOperator("set", base, indices + settle(new)) ?: decline("missing set"))
            Block(out, Builtins.unit)
        }
        else -> {
            val out = ArrayList<Expr>()
            compound(place(target, out), name, right, out)
        }
    }

    private fun compound(place: Place, name: String, right: Int, out: MutableList<Expr>): Expr {
        val old = receiver(place.read())
        val vars = open.size
        val lambdas = postponed.size
        val value = argument(right)
        // The first operator that takes the value decides what is still open in it.
        val both = place.writable && (value is Deferred || open.size > vars) && operators(name + "Assign", old).each { true } && operatorFits(name, old, value)
        val direct = tryOperator(name + "Assign", old, listOf(value), vars, lambdas)
        if (direct != null) {
            if (both || place.writable && operatorFits(name, old, value)) decline("ambiguous compound assignment")
            out.add(direct)
        } else {
            val new = tryOperator(name, old, listOf(value), vars, lambdas) ?: decline("missing operator")
            out.add(place.write(settle(new)))
        }
        return if (out.size == 1) out[0] else Block(out, Builtins.unit)
    }

    /** `x?.p = value` does nothing for null, and does not evaluate the value either. */
    private fun assignSafely(target: Int, op: Int, right: Int): Expr = safely(target) { place, out ->
        if (op == EQ) { out.add(place.write(full(right, place.type))); Block(out, Builtins.unit) } else compound(place, binaryNames.getValue(op), right, out)
    }

    /** Changes the property that a safe access names, unless the receiver is null. */
    private inline fun safely(target: Int, change: (Place, MutableList<Expr>) -> Expr): Expr = present(target) { self ->
        val selector = ast.last(target)
        if (ast.kind(selector) != REFERENCE_EXPRESSION) decline("assignment target ${kindNames[ast.kind(selector)]}")
        val out = ArrayList<Expr>()
        assigning = true
        val found = selectName(self, ast.name(selector), true)
        assigning = false
        change(placeOf(found, out), out).also { it.line = lineOf(target) }
    }

    /** What was made of a safe access, for the expression around it that depends on the same receiver. */
    private val selected = HashMap<Int, Expr>()

    /** The safe access that decides whether `a?.b[i]` happens at all, or -1. */
    private fun safeBase(n: Int): Int {
        var base = n
        while (ast.kind(base) == ARRAY_ACCESS_EXPRESSION) base = ast.first(base)
        return if (base != n && ast.kind(base) == SAFE_ACCESS_EXPRESSION && base !in selected) base else -1
    }

    /** In `a?.b[i]`, the index and the access are as conditional as `b`. */
    private inline fun underSafe(access: Int, use: () -> Expr): Expr = present(access) { self ->
        val vars = open.size
        val lambdas = postponed.size
        val e = selector(self, ast.last(access), null, false)
        complete(vars, lambdas)
        selected[access] = settle(e)
        use().also { selected.remove(access) }
    }

    /** Does something with the receiver of a safe access unless it is null. */
    private inline fun present(access: Int, use: (Expr) -> Expr): Expr {
        val source = receiver(full(ast.first(access), null))
        if (needless(source)) decline("needless null check of a type parameter")
        val l = Local("\$safe", source.type, false).also { it.kept = source }
        l.owner = frame
        val before = flow
        val k = key(source)
        flow = flow.learn(l, Builtins.any).learn(k, Builtins.any)
        val e = use(GetLocal(l, refine(k, refine(l, l.type))))
        flow = before.join(flow)
        val type = if (e.type == Builtins.unit) e.type else orNull(e.type)
        val none = if (type === Builtins.unit) null else Const(null, Builtins.nothingOrNull)
        return Block(listOf(SetLocal(l, source, declares = true), If(Equals(GetLocal(l, l.type), Const(null, Builtins.nothingOrNull), true, true), e, none, type)), type)
    }

    /** Whether the value of the operator could be assigned to what it is applied to. */
    private fun operatorFits(name: String, receiver: Expr, arg: Expr): Boolean =
        infer.check { choose(operators(name, receiver), listOf(CallArg(null, false, arg)), null, null)?.let { infer.sub(it.result, receiver.type) } == true }

    /** Whether `base[indices]` could also get the value of the operator. */
    private fun setFits(name: String, old: Expr, arg: Expr, base: Expr, indices: List<Expr>): Boolean = infer.check {
        val new = choose(operators(name, old), listOf(CallArg(null, false, arg)), null, null)
        new != null && Local("\$new", infer.zonk(new.result), false).let { l -> choose(operators("set", base), (indices + GetLocal(l, l.type)).map { CallArg(null, false, it) }, null, null) } != null
    }

    private fun assign(target: Int, right: Int): Expr {
        if (ast.kind(target) == ARRAY_ACCESS_EXPRESSION) {
            val base = full(ast.first(target), null)
            val vars = open.size
            val lambdas = postponed.size
            val indices = indices(target).map { argument(it) }
            return tryOperator("set", base, indices + argument(right), vars, lambdas) ?: decline("missing set")
        }
        val out = ArrayList<Expr>()
        val place = place(target, out)
        out.add(place.write(full(right, place.type)))
        return if (out.size == 1) out[0] else Block(out, Builtins.unit)
    }

    private fun indices(n: Int): List<Int> { val list = ArrayList<Int>(); ast.each(ast.child(n, INDICES)) { list.add(it) }; return list }

    private fun argument(n: Int): Expr {
        if (branches(n) && givesLambda(n)) {
            if (assignedNames(ast, n).isNotEmpty()) decline("assignment beside a lambda in a branch")
            return Deferred(n, Builtins.nothing)
        }
        val e = resolve(n, null, true)
        return if (e is Qualifier) instance(e, true) else e
    }

    private fun temp(e: Expr, out: MutableList<Expr>): Expr {
        if (e is Const || e is ObjectRef || e is ThisRef || e is GetLocal && !e.local.isVar && e.local.delegate == null) return e
        val l = Local("\$tmp", inferredType(e), false)
        l.kept = e
        l.owner = frame
        l.alias = key(e)
        out.add(SetLocal(l, e, declares = true))
        return GetLocal(l, l.type)
    }

    private abstract class Place(val type: Type, val writable: Boolean) {
        abstract fun read(): Expr
        abstract fun write(value: Expr): Expr
    }

    /** Something that can stand left of an assignment. Its operands are evaluated once, into [out]. */
    private fun place(n: Int, out: MutableList<Expr>): Place {
        when (ast.kind(n)) {
            REFERENCE_EXPRESSION -> {
                val name = ast.name(n)
                assigning = true
                val found = named(name, forWrite = true) ?: decline("unresolved reference: $name")
                assigning = false
                return placeOf(found, out)
            }
            DOT_QUALIFIED_EXPRESSION -> {
                val selector = ast.last(n)
                if (ast.kind(selector) != REFERENCE_EXPRESSION) return value(n)
                if (ast.kind(ast.first(n)) == SUPER_EXPRESSION) {
                    assigning = true
                    val e = superSelect(ast.first(n), selector, null, false)
                    assigning = false
                    return placeOf(e, out)
                }
                val left = resolve(ast.first(n), null, false)
                val base = if (left is Qualifier) null else temp(settle(left), out)
                assigning = true
                val e = if (base == null) qualified(left as Qualifier, selector, true) else selectName(base, ast.name(selector), true)
                assigning = false
                return placeOf(e, out)
            }
            THIS_EXPRESSION, CALL_EXPRESSION -> return value(n)
            BINARY_EXPRESSION -> return if (ast.kind(ast.first(ast.child(n, OPERATION_REFERENCE))) == ELVIS) value(n) else decline("assignment target")
            else -> decline("assignment target ${kindNames[ast.kind(n)]}")
        }
    }

    /** A value that only `plusAssign` and its like can change. */
    private fun value(n: Int): Place {
        val e = full(n, null)
        return object : Place(e.type, false) {
            override fun read() = e
            override fun write(value: Expr) = decline("assignment target")
        }
    }

    private fun placeOf(e: Expr, out: MutableList<Expr>): Place = when (e) {
        is GetLocal -> object : Place(e.local.type, e.local.isVar) {
            override fun read() = readLocal(e.local)
            override fun write(value: Expr) = writeLocal(e.local, value)
        }
        is GetField -> object : Place(e.prop.type, e.prop.isVar || decline("value reassigned")) {
            override fun read() = e
            override fun write(value: Expr) = SetField(e.prop, e.dispatch, convertOrDecline(value, e.prop.type))
        }
        is GetProp -> {
            val declared = declaredType(e)
            object : Place(declared, e.prop.isVar) {
                override fun read() = if (constructing != null && e.dispatch is ThisRef && e.prop.owner === constructing) readProperty(e.prop, e.owner, e.dispatch, null) else e
                override fun write(value: Expr): Expr = writeProperty(e, declared, value)
            }
        }
        else -> decline("assignment target")
    }

    private fun declaredType(e: GetProp): Type = e.declared ?: e.type

    private fun writeLocal(l: Local, value: Expr): Expr {
        convertOrDecline(value, l.type)
        l.delegate?.let { d ->
            if (!l.isVar) decline("value reassigned")
            return delegateWrite(readLocal(d.holder), d.property, Const(null, Builtins.nothingOrNull), value)
        }
        if (!l.isVar) {
            if (!l.uninitialized || l in flow.touched) decline("value reassigned")
            if (l.owner !== frame && !inPlaceUpTo(l.owner as Frame)) decline("captured value assigned")
        }
        flow = flow.forget(l).assign(l)
        if (closureUpTo(l) != null) l.raced += infer.zonk(value.type)
        learnAssigned(l, value)
        implies(l, value, !l.isVar || value is GetLocal || value is GetProp)
        return SetLocal(l, value)
    }

    private fun inPlaceUpTo(owner: Frame): Boolean {
        var f: Frame? = frame
        while (f != null && f !== owner) {
            if (!f.exactlyOnce) return false
            f = f.parent
        }
        return f != null
    }

    private fun writeProperty(e: GetProp, declared: Type, value: Expr): Expr {
        val p = e.prop
        convertOrDecline(value, declared)
        checkAccessor(p, setter = true)
        copied(p)
        ofPrivate(p, e.dispatch)
        signature(e.dispatch)
        hiddenSetter(p)
        val projected = e.receiver?.let { infer.zonk(it.type) }.let { if (it is FlexType) it.lower else it }
        if (projected is ClassType && projected.args.any { it.variance != Variance.INV || it.type is CapturedType } && p.type !is ClassType) decline("write through a projection")
        if (e.owner?.args.orEmpty().any { it.variance != Variance.INV || it.type is CapturedType } && p.type !is ClassType) decline("write through a projection")
        unsafely(p, listOf(p.type), e.dispatch, e.owner)
        val k = key(e)
        val c = constructing
        if (c != null && p.owner === c && isBuilt(e.dispatch, c) && (e.dispatch !is ThisRef || p.delegated) && initializing in 0..p.node && readsNow()) decline("assignment before the declaration")
        val own = c != null && p.owner === c && e.dispatch is ThisRef && (e.dispatch.owner === c)
        if (own && p.origin == Origin.SOURCE && !p.delegated && p.param == null && p.receiver == null) {
            if (initializing in 0..p.node && readsNow()) decline("assignment before the declaration")
            // After `this as Other` the name can mean the property of the other class.
            if (memberTypesOf(e.dispatch.type).any { !it.symbol.ancestry.containsKey(c) && it.symbol.allProperties(p.name).isNotEmpty() }) decline("property of a class that `this` is cast to")
            if (!p.isVar) {
                if (p.initialized() || p in flow.touched || !p.hasField) decline("value reassigned")
                if (frame !== constructingFrame && !(runsNow() && generateSequence(frame) { it.parent }.takeWhile { it !== constructingFrame }.all { it.inlined })) decline("value assigned in a closure")
            }
            flow = flow.assign(p)
            if (!p.isVar || p.setter == null || !p.initialized() && p.setterNode < 0 && p.closed) return SetField(p, e.dispatch, value).also {
                if (k != null) { flow = flow.forget(k); learnAssigned(k, declared, value) }
            }
        } else if (!p.isVar) {
            decline("value reassigned")
        }
        if (!canSee(p, e.dispatch, p.setterVisibility)) decline("invisible setter")
        // K2 asks about the setter of the declared type of the receiver.
        if (p.setterVisibility == Visibility.PROTECTED && p.visibility != Visibility.PROTECTED && e.dispatch?.let { d -> plainType(d).let { it != null && infer.zonk(it) != infer.zonk(d.type) } } == true) decline("invisible setter")
        if (p.origin == Origin.JAVA && p.javaGetter != null && p.javaSetter == null) decline("value reassigned")
        if (k != null) flow = flow.forget(k)
        expand(p)
        return SetProp(p, e.dispatch, e.receiver, value, e.viaSuper).also { it.contexts = e.contexts }
    }

    /** The class whose constructor code is being resolved. Its properties can still be assigned. */
    var constructing: SourceClass? = null
    var constructingFrame: Frame? = null

    // ---- names ----

    /** Whether a closure assigns the variable, so that no other one can stand for it. */
    private fun shifts(l: Local): Boolean = l.raced.isNotEmpty() || l.isVar && closureUpTo(l).let { it != null && (it < 0 || l.name in changedLater(it)) }

    /** Whether the variable is still what is known of it. What the code learns can count later if it does not count where it is not [read]. */
    private fun stable(l: Local, read: Boolean = true): Boolean = l.delegate == null && !l.shared && (!l.isVar || l.owner != null && !changes(l, read))

    /**
     * Whether the variable can stop being what is known of it. A closure that
     * reads it must not run after an assignment to it, but for those before in
     * the closure itself. They count like those of the closures that are there
     * already, which must not assign something else.
     */
    private fun changes(l: Local, read: Boolean): Boolean {
        val closure = closureUpTo(l)
        if (closure != null && l.name in (if (closure < 0) foreign else changedLater(closure)) && (closure < 0 || read && assignedAfter(ast, root, closure, l.name, here))) return true
        if (l.isVar && frame !== l.owner && besides(l)) return true
        return l.raced.isNotEmpty() && (racing(l) || flow.facts[l].orEmpty().any { known -> !l.raced.all { t -> infer.check { infer.sub(t, known) } } })
    }

    /** Whether this is in a lambda beside another one that assigns the variable, both arguments of one call. K2 does not say which of them runs first. */
    private fun besides(l: Local): Boolean {
        var n = here
        while (n > root) {
            if (ast.kind(n) == LAMBDA_EXPRESSION && ast.kind(ast.parent(n)).let { it == VALUE_ARGUMENT || it == LAMBDA_ARGUMENT }) {
                val call = ast.parent(n).let { a -> ast.parent(a).let { if (ast.kind(it) == VALUE_ARGUMENT_LIST) ast.parent(it) else it } }
                for (a in ast.children(ast.child(call, VALUE_ARGUMENT_LIST), VALUE_ARGUMENT) + ast.children(call, LAMBDA_ARGUMENT)) if (ast.last(a).let { it != n && ast.kind(it) == LAMBDA_EXPRESSION && l.name in assignedNames(ast, it) }) return true
            }
            n = ast.parent(n)
        }
        return false
    }

    /** Whether a lambda in an earlier argument of a call assigns the variable. K2 resolves the lambda after all arguments. */
    private fun racing(l: Local): Boolean {
        var n = here
        while (n > root) {
            if (ast.kind(n) == VALUE_ARGUMENT) for (a in ast.children(ast.parent(n), VALUE_ARGUMENT)) {
                if (a >= n) break
                if ((a until ast.next(a)).any { ast.kind(it) == LAMBDA_EXPRESSION && l.name in assignedNames(ast, it) }) return true
            }
            n = ast.parent(n)
        }
        return false
    }

    /** The outermost closure around this place that does not declare the variable, -1 if it is not in this body, or null if there is none. */
    private fun closureUpTo(l: Local): Int? {
        var f: Frame? = frame
        var closure: Int? = null
        while (f != null && f !== l.owner) {
            if (f.closure >= 0) closure = f.closure
            f = f.parent
        }
        return if (f == null) -1 else closure
    }

    /** What the facts about the value of an expression are under. Without [read] they are still to be learned. */
    fun key(e: Expr, read: Boolean = true): Any? = when (e) {
        is GetLocal -> e.local.alias ?: if (stable(e.local, read)) e.local else null
        is ThisRef -> e.owner
        is GetProp -> {
            val p = e.prop
            val fixed = !p.isExpect && !p.isVar && !p.customGetter && !p.delegated && p.receiver == null && (p.origin != Origin.JAVA && (p.closed || p.owner?.let { it.isObject || it.modality == Modality.FINAL && it.kind != ClassKind.ENUM } == true || e.dispatch != null && p.owner?.isInterface != true && last(infer.zonk(e.dispatch.type))) || p.origin == Origin.JAVA && p.javaGetter == null)
            if (!fixed || !module.isOwn(p)) null
            else if (e.dispatch == null) PropKey(null, p) else key(e.dispatch)?.takeIf { it !is Local || it.raced.isEmpty() }?.let { PropKey(it, p) }
        }
        is ObjectRef -> e.symbol
        is Block -> null
        is Cast -> if (!e.safe) key(e.value, read) else null
        is NotNull -> key(e.value, read)
        else -> null
    }

    /** Whether the values of a type are of one class that has no subclasses. */
    private fun last(t: Type): Boolean = when (t) {
        is ClassType -> t.symbol.modality == Modality.FINAL && (t.symbol.kind == ClassKind.CLASS || t.symbol.isObject)
        is InterType -> t.parts.any { last(it) }
        else -> false
    }

    /** [declared] refined by what the flow knows about [key]. */
    private fun refine(key: Any?, declared: Type): Type {
        val t = refined(key, declared)
        if (t == Builtins.nothing && flow.facts[key].orEmpty().any { it == t }) decline("value of an impossible type")
        return if (admitsNull(t) && flow.facts[key].orEmpty().any { it == Builtins.nothingOrNull }) Builtins.nothingOrNull else t
    }

    /** A value that is known to be null still has the members of its type. */
    private fun selectable(e: Expr): Expr {
        if (e.type == Builtins.nothingOrNull) e.type = selectableType(e)
        return e
    }

    private fun selectableType(e: Expr): Type = when (e) {
        is GetLocal -> refined(key(e), refined(e.local.takeIf { stable(it) }, e.local.type))
        is GetProp -> refined(key(e), e.declared!!)
        else -> e.type
    }

    private fun refined(key: Any?, declared: Type): Type {
        val facts = flow.facts[key ?: return declared] ?: return declared
        var t = declared
        for (learned in facts) {
            // A value of Java that is null has the type that says so.
            if (t is FlexType && learned == t.upper) { t = learned; continue }
            if (learned == Builtins.nothingOrNull) continue
            // K2 learns nothing about the open part from the type that the value has as well.
            if (learned != Builtins.any && partOpen(declared)) decline("smart cast of an open type")
            if (learned is FlexType && t !is FlexType && admitsNull(t) && infer.check { infer.sub(learned, t) }) { t = learned; continue }
            val fact = if (admitsNull(t) || learned == Builtins.any) learned else definite(learned)
            t = when {
                fact == Builtins.any -> definite(t)
                infer.check { infer.sub(t, fact) } -> t
                infer.check { infer.sub(fact, t) } -> fact
                fact is ClassType && fact.symbol === Builtins.nothing.symbol -> t
                t == Builtins.nothingOrNull && !admitsNull(fact) -> decline("value of an impossible type")
                else -> {
                    val known = if (admitsNull(fact)) t else definite(t)
                    if (infer.check { infer.sub(fact, known) }) fact else InterType((if (known is InterType) known.parts else listOf(known)) + fact)
                }
            }
        }
        return t
    }

    /** A parameter that the default of another one names too early. It is only wrong to call it. */
    override fun callee(l: Local): Expr = if (l.ahead) GetLocal(l, l.type) else readLocal(l)

    override fun readLocal(l: Local): Expr {
        l.delegate?.let { d ->
            val e = settle(delegateRead(GetLocal(d.holder, d.holder.type), d.property, Const(null, Builtins.nothingOrNull)))
            return if (e.type == l.type && e.type.classType?.ext == l.type.classType?.ext) e else Cast(e, l.type, false, l.type)
        }
        if (l.ahead || l.uninitialized && !l.lateinit && l !in flow.assigned) decline("variable must be initialized")
        if (l.never && flow.dead) decline("variable of the type Nothing")
        // The code around the variable can opt in to its type without the code that uses it.
        checkUse(listOf(l.type), if (here >= 0) here else root)
        if (limits().limited && (l.owner as? Frame)?.let { l !== it.receiver && it.params.contains(l) } == true) signature(listOf(l.type))
        val e = GetLocal(l, refine(l.alias.takeIf { it != null } ?: if (stable(l)) l else null, refine(if (stable(l)) l else null, l.type)))
        if (l.type == Builtins.nothingOrNull && e.type == Builtins.nothing) decline("value of an impossible type")
        flow.implied[l]?.takeIf { stable(l) && l.raced.isEmpty() }?.let { i ->
            if (i.yes.isNotEmpty()) e.yes = flow.learn(i.yes)
            if (i.no.isNotEmpty()) e.no = flow.learn(i.no)
        }
        return e
    }

    override fun implicitThis(s: Scope): Expr? = when (s) {
        is ReceiverScope -> selectable(readLocal(s.local)).also { if (Nulled(s.local) in flow.facts && !admitsNull(it.type)) decline("receiver of an impossible type") }
        is ClassScope -> if (s.static) (if (s.symbol.isObject) ObjectRef(s.symbol) else null) else thisOf(s.symbol)
        else -> null
    }

    private fun privateTo(c: ClassSymbol): Boolean = c.visibility != Visibility.PUBLIC && !module.visible(c, scope, file)

    /** Tests for what does not exist yet while [constructingFrame] runs. */
    var pending: List<(Any) -> Boolean> = emptyList()

    /** Whether the code runs as part of the initialization, and not when something calls it later. */
    private fun runsNow(): Boolean = constructingFrame.let { f -> f != null && (frame === f || inPlaceUpTo(f)) }

    /** Whether code can run while the value is made. K2 counts each lambda that is inlined, with a contract or without. */
    private fun readsNow(): Boolean = runsNow() || constructingFrame != null && generateSequence(frame) { it.parent }.takeWhile { it !== constructingFrame }.all { it.inlined || it.exactlyOnce } && generateSequence(frame) { it.parent }.any { it === constructingFrame }

    private fun pendingHere(): List<(Any) -> Boolean> {
        if (!readsNow()) return emptyList()
        val file = file
        val owner = constructing
        val at = initializing
        val known = flow
        return if (at < 0) pending else pending + { s -> s is PropertySymbol && s.owner === owner && s.file === file && (s.hasField || s.delegated) && s.param == null && (s.node >= at || !s.initialized() && !s.delegated && !s.isLateinit && s !in known.assigned) }
    }

    /** Declines an object that its own constructor or an enum constant uses too early. */
    private fun existing(e: Expr?) {
        if (e !is ObjectRef) return
        checkUse(e.symbol)
        if (frame.beforeSuper === e.symbol && generateSequence(frame) { it.parent }.all { it.parent == null || it.exactlyOnce }) decline("object used before it exists")
        if (pending.isNotEmpty() && readsNow() && pending.any { it(e.symbol) }) decline("companion used before it exists")
        if (limits().limited) copied(e.type)
    }

    private fun thisOf(c: ClassSymbol): Expr {
        if (frame.beforeSuper === c) decline("instance used before super constructor")
        return ThisRef(c, refine(c, c.self))
    }

    override fun canSee(s: CallableSymbol, dispatch: Expr?, visibility: Visibility): Boolean = !s.hidden && when (visibility) {
        Visibility.PUBLIC -> true
        Visibility.INTERNAL -> module.isOwn(s)
        Visibility.LOCAL -> s.origin == Origin.SOURCE
        Visibility.PACKAGE -> (s.owner?.pack ?: s.pack) == file.pack
        Visibility.PRIVATE -> if (s.owner == null) s.file === file else if (module.ownOnly(s) && (dispatch as? ThisRef)?.owner !== s.owner) decline("private to this") else s.origin == Origin.SOURCE && s.owner!!.sharer.let { c -> enclosing().any { inside(it, c) } }
        Visibility.PROTECTED -> {
            val owner = s.owner!!
            enclosing().any { c ->
                // What a companion object inherits is visible all through the class it stands in, and in its subclasses.
                dispatch != null && owner.pack == file.pack && memberTypes(infer.zonk(dispatch.type)).any {
                    it.symbol.companionObject && c.ancestry.containsKey(it.symbol.outer!!) && it.symbol.ancestry.containsKey(owner) && (inside(c, it.symbol.outer!!) || staticMember(s) || decline("protected member of a companion"))
                } ||
                (c.ancestry.containsKey(owner) || owner.outer != null && owner.companionObject && c.ancestry.containsKey(owner.outer!!) && (inside(c, owner.outer!!) || staticMember(s) || decline("protected member of a companion"))) && (dispatch == null || dispatch is ThisRef || dispatch is ObjectRef && owner.companionObject ||
                    dispatch is SuperRef || memberTypes(infer.zonk(dispatch.type)).any { it.symbol.ancestry.containsKey(c) }) || inside(c, owner)
            } || s.origin == Origin.JAVA && owner.pack == file.pack
        }
    }

    /** K2 looks for the annotation of the property here, and not for those of its accessors. */
    private fun staticMember(s: CallableSymbol): Boolean = s is PropertySymbol && (s.isConst || s.jvmField) || s.traits(false)?.static == true && (s !is PropertySymbol || (!s.isVar || s.traits(true)?.static == true) && (s.file == null || s.file!!.ast.let { of ->
        of.children(of.child(s.node, MODIFIER_LIST), ANNOTATION_ENTRY).any { annotationName(of, it) == "JvmStatic" && !of.has(it, ANNOTATION_TARGET) }
    }))

    private fun inside(c: ClassSymbol, outer: ClassSymbol): Boolean = c === outer || c.outer?.let { inside(it, outer) } ?: ((c as? SourceClass)?.home?.owner?.let { inside(it, outer) } ?: false)

    private fun enclosing(): List<ClassSymbol> {
        val result = ArrayList<ClassSymbol>()
        var s: Scope? = scope
        while (s != null) {
            if (s is ClassScope) result.add(s.symbol)
            s = s.parent
        }
        frame.owner?.let { if (it !in result) result.add(it) }
        return result
    }

    /** A simple name as a value or a qualifier. */
    private fun named(name: String, forWrite: Boolean = false): Expr? {
        val steps = tower()
        val first = steps.indices.firstNotNullOfOrNull { i -> named(steps[i], name, forWrite)?.let { it to i } } ?: return if (module.hasPackage(name)) Qualifier(null, name) else null
        val c = (first.first as? Qualifier)?.symbol ?: return first.first
        // A class that is no value gives way to a value from further out.
        if (c.isObject || c.companion != null) return first.first
        sawObject = null
        val value = (first.second until steps.size).firstNotNullOfOrNull { named(steps[it], name, forWrite, values = true) } ?: return first.first.also { (it as Qualifier).behind = sawObject }
        // K2 takes the object for some uses of the name.
        if (sawObject != null) decline("object behind a class of its name")
        return value
    }

    private fun named(step: Step, name: String, forWrite: Boolean, values: Boolean = false): Expr? {
        when (step) {
            is LocalStep -> when (val s = step.scope) {
                is LocalScope -> {
                    s.variables[name]?.let { return if (forWrite) GetLocal(it, it.type) else readLocal(it) }
                    s.classes[name]?.let { if (!values) return Qualifier(it, null) else pass(it) }
                }
                is FieldScope -> if (name == "field") return GetField(s.prop, s.dispatch(this), s.prop.type)
                else -> Unit
            }
            is SelfStep -> selectOrNull(valueOf(step), name, forWrite)?.let { return it }
            is StaticStep -> {
                staticProperties(step.owner, name).firstOrNull()?.let { return readProperty(it, null, null, null) }
                step.owner.classifier(name)?.let { if (!values) return Qualifier(target(it), null, it as? AliasSymbol) else pass(it) }
            }
            is FileStep -> {
                val s = step.scope
                val found = s.classifier(name).let { if (values && it != null) { pass(it); null } else it }
                val at = if (found == null) -1 else s.classifierLevel(name)
                for ((i, level) in s.propertyLevels(name).withIndex()) {
                    val own = level.filter { it.receiver == null && supplied(it, null) }
                    if (own.size > 1) decline("ambiguous property")
                    own.singleOrNull()?.let { return topProperty(it) }
                    if (i == at) return Qualifier(target(found!!), null, found as? AliasSymbol)
                }
                found?.let { return Qualifier(target(it), null, it as? AliasSymbol) }
            }
        }
        return null
    }

    /** What the search for a property behind a class has come by first that is a value itself. */
    private var sawObject: Any? = null

    private fun pass(c: Any) {
        val symbol = c as? ClassSymbol ?: ((c as? AliasSymbol)?.target as? ClassType)?.symbol ?: return
        if (symbol.isObject || symbol.companion != null) sawObject = sawObject ?: c
    }

    private fun target(c: Any): ClassSymbol = when (c) {
        is ClassSymbol -> c.also { if (!module.visible(it, scope, file)) decline("invisible class"); if (it.optionalTargets != null) decline("annotation class that can only annotate") }
        is AliasSymbol -> { if (!module.visible(c, scope, file)) decline("invisible alias"); checkUse(c); (c.target as? ClassType)?.takeIf { !it.nullable }?.symbol ?: decline("alias qualifier") }
        else -> decline("type parameter as a value")
    }

    /** The object that a name means. One from further out than a class of that name counts only where the name is a [value], and not before a dot or an operator. */
    private fun instance(q: Qualifier, value: Boolean = false): Expr {
        if (value) q.behind?.let { return (instance(Qualifier(target(it), null)) as ObjectRef).also { o -> o.behind = true } }
        if (value) beside(q)?.let { return it }
        val c = q.symbol ?: decline("package as a value")
        val o = if (c.isObject) c else c.companion ?: decline("class without a companion as a value")
        if (privateTo(o)) decline("invisible companion")
        return ObjectRef(o).also { existing(it) }
    }

    /** The property of a companion behind a nested class of its name that is no value itself. Like the object above, it counts only where the name is a value. */
    private fun beside(q: Qualifier): Expr? {
        val c = q.symbol ?: return null
        val k = q.within?.companion ?: return null
        if (c.isObject || c.companion != null) return null
        if (privateTo(k)) decline("invisible companion")
        return selectOrNull(ObjectRef(k), c.name, false)?.also { besides.add(it) }
    }

    private val besides = ArrayList<Expr>(0)

    /** Whether the operand is a name that K2 takes for a class of the name where an operator asks for a member of it. */
    private fun standsBehind(e: Expr): Boolean = e.real.let { x -> x is ObjectRef && x.behind || besides.any { it === x } }

    private fun qualified(q: Qualifier, n: Int, forWrite: Boolean = false): Expr {
        val name = ast.name(n)
        val c = q.symbol
        if (c == null) {
            val pack = q.pack!!
            val props = module.properties(pack, name).filter { it.receiver == null && file.sees(it) }
            if (props.size > 1) decline("ambiguous property")
            props.singleOrNull()?.let { return readProperty(it, null, null, null) }
            module.classifier(pack, name)?.let { return Qualifier(target(it), null, it as? AliasSymbol) }
            if (module.hasPackage("$pack/$name")) return Qualifier(null, "$pack/$name")
            decline("unresolved reference: $name")
        }
        val nested = c.nested(name)
        if (c.isObject) selectOrNull(ObjectRef(c), name, forWrite)?.let { if (nested != null && it is GetProp && it.prop.lowPriority) decline("property of low priority"); return it }
        if (q.aliased && (nested != null || c.alias(name) != null)) decline("nested class by an alias of the outer one")
        if (nested != null && c.origin == Origin.JAVA && staticProperties(c, name).isNotEmpty()) decline("field and class of one name")
        // A nested object named `entries` hides the list of entries.
        if (nested != null && name == "entries") return Qualifier(target(nested), null)
        staticProperties(c, name).firstOrNull()?.let { return readProperty(it, null, null, null) }
        nested?.let { return Qualifier(target(it), null).also { q -> if (!forWrite) q.within = c } }
        c.alias(name)?.let { return Qualifier(target(it), null, it) }
        c.companion?.let { k -> if (privateTo(k)) decline("invisible companion"); selectOrNull(ObjectRef(k), name, forWrite)?.let { return it } }
        decline("unresolved reference: $name")
    }

    private fun readMember(name: String, receiver: Expr): Expr = selectOrNull(receiver, name, false) ?: decline("missing member")

    private fun selectName(receiver: Expr, name: String, forWrite: Boolean = false): Expr = selectOrNull(receiver, name, forWrite) ?: decline("unresolved reference: $name")

    private fun selectOrNull(receiver: Expr, name: String, forWrite: Boolean): Expr? {
        if (!without(receiver, name)) {
            val own = memberProperties(receiver, name)
            if (own.size > 1) decline("ambiguous property")
            own.singleOrNull()?.let { return it }
            synthetic(receiver, name)?.let { return it }
        }
        // Extensions that are members of an instance in sight, then those of the file.
        val low = ArrayList<List<PropertySymbol>>(0)
        for (step in tower()) when (step) {
            is SelfStep -> {
                val self = valueOf(step)
                val found = members(infer.zonk(self.type), name) { c, n -> c.allProperties(n) }.filter { (p, _) -> p.receiver != null && canSee(p, self) }
                for ((p, owner) in found) extensionRead(p, owner, self, receiver)?.let { return it }
            }
            is FileStep -> for (level in step.scope.propertyLevels(name)) {
                val (last, first) = level.partition { it.lowPriority }
                extensionProperty(first, receiver)?.let { return it }
                if (last.isNotEmpty()) low.add(last)
            }
            else -> Unit
        }
        // One of low priority only counts if no other scope has a normal one.
        for (level in low) extensionProperty(level, receiver)?.let { return it }
        return null
    }

    override fun extensionValue(p: PropertySymbol, receiver: Expr): Expr? {
        val o = holder(p)
        return extensionRead(p, o?.first, o?.second, receiver)
    }

    private fun extensionProperty(level: List<PropertySymbol>, receiver: Expr): Expr? {
        val all = level.filter { it.receiver != null }
        if (all.size == 1) return extensionValue(all[0], receiver)
        // Only the chosen one has to have a type by now.
        val found = all.filter { p -> infer.check { extensionFor(p, holder(p)?.first, receiver) != null } }
        if (found.isEmpty()) return null
        if (found.size == 1) return extensionValue(found[0], receiver)
        fun suits(p: PropertySymbol, q: PropertySymbol) = infer.check { moreSpecific(p.receiver!!, Subst.of(q.typeParams, q.typeParams.map { InferVar(it).type })(q.receiver!!), receiver) }
        val best = found.filter { p -> found.all { q -> p === q || suits(p, q) } }.let { all ->
            if (all.size != 1 && found.any { it.contexts > 0 }) decline("overload with context parameters")
            // Of equals the one without type parameters wins.
            if (all.size == 1) all else found.filter { p -> found.all { q -> p === q || if (p.typeParams.isEmpty() && q.typeParams.isEmpty()) suits(p, q) else p.typeParams.isEmpty() } }
        }
        return extensionValue(best.singleOrNull() ?: decline("ambiguous property"), receiver)
    }

    /** What the type parameters of the property and of its owner stand for on the receiver, and its context. Null when it is not for the receiver. */
    private fun extensionFor(p: PropertySymbol, owner: ClassType?, receiver: Expr): Pair<Subst, List<Expr>>? {
        val vars = p.typeParams.map { InferVar(it) }
        val subst = Subst.of(p.typeParams, vars.map { it.type }).then(owner?.let { substOf(it) } ?: Subst.NONE)
        for ((i, q) in p.typeParams.withIndex()) for (b in q.bounds) if (b != Builtins.anyOrNull && !infer.sub(vars[i].type, subst(b))) return null
        // Before a dot a literal has the type that it has alone.
        val self = infer.zonk(receiver.type).let { if (it is LitType) it.default() else infer.captured(receiver.type) }
        if (!infer.sub(self, subst(p.receiver!!))) return null
        val values = p.contextParams.map { contextValue(subst(it.type)) ?: return null }
        val place = use
        if (place != null && p.typeParams.size == 1 && (infer.zonk(p.type.let(subst::invoke)) as? ClassType)?.args?.singleOrNull()?.type.let { it is VarType && it.v === vars[0] } && (subst(p.receiver!!) as? ClassType)?.args?.singleOrNull()?.type.let { it is VarType && it.definite }) {
            // `T::class.java` is a Class of T or of its part without null, whichever its place asks for.
            val t = subst(p.type)
            if (place.expected != null && infer.check { infer.sub(t, place.expected) }) infer.sub(t, place.expected)
            if (place.dependent && vars[0].fixed == null) { open.add(vars[0]); return subst to values }
        }
        for (v in vars) if (v.fixed == null && !infer.fix(v, infer.solve(v) ?: decline("not enough information to infer a type"))) return null
        return subst to values
    }

    /** What the place of a property asks of it. */
    private class Use(val expected: Type?, val dependent: Boolean)
    private var use: Use? = null

    private fun extensionRead(p: PropertySymbol, owner: ClassType?, dispatch: Expr?, receiver: Expr): Expr? {
        val m = infer.mark()
        val (subst, values) = extensionFor(p, owner, receiver) ?: run { infer.rollback(m); return null }
        if (p.delegated && p.origin == Origin.SOURCE && initializing in 0..p.node && readsNow() && (constructing?.let { p.owner === it && isBuilt(dispatch, it) } ?: (p.owner == null && p.file === file))) decline("property must be initialized")
        checkUse(p, dispatch)
        checkAccessor(p, setter = false)
        reached(p, dispatch, receiver)
        if (limits().limited) copied(p)
        if (p.name == "isInitialized" && p.pack == "kotlin" && p.origin != Origin.SOURCE) return isInitialized(receiver)
        val t = infer.approximate(infer.zonk(subst(p.type)), true)
        expand(p)
        val e = GetProp(p, dispatch, receiver, t)
        e.declared = t
        e.contexts = values
        promised(p, e, subst)
        return e
    }

    /** Learns from the contract of a getter. */
    private fun promised(p: PropertySymbol, e: GetProp, subst: Subst) {
        val contract = p.contract ?: return
        applyContract(contract, e, emptySet(), subst) { if (it == 0) e.receiver ?: e.dispatch else e.contexts[it - 1] }
    }

    /** `::x.isInitialized` reads the field of a `lateinit` property in reach. */
    private fun isInitialized(receiver: Expr): Expr {
        val p = (receiver as? PropertyRef)?.prop?.takeIf { it.isLateinit && it.hasField && it.origin == Origin.SOURCE } ?: decline("isInitialized of another value")
        val owner = p.owner
        if (inlined != null) decline("isInitialized in an inline function")
        if (if (owner == null) p.file !== file else generateSequence(scope) { it.parent }.none { it is ClassScope && it.symbol === owner }) decline("isInitialized out of reach")
        return Equals(GetField(p, receiver.bound, p.type.with(true)), Const(null, Builtins.nothingOrNull), false, true)
    }

    /** Whether a class of Java was the first to declare the getter [name]. */
    private fun fromJava(c: ClassSymbol, name: String): Boolean {
        // A class such as `Throwable` has functions of the class in Java that it stands for.
        val declaring = c.ancestry.keys.filter { a -> a.functions(name).any { (a.origin == Origin.JAVA || it.origin != Origin.JAVA) && it.params.isEmpty() && it.receiver == null && !it.isStatic && it.visibility != Visibility.PRIVATE && (it.visibility != Visibility.PACKAGE || c.origin == Origin.JAVA) } }
        return declaring.isEmpty() || declaring.all { it.origin == Origin.JAVA } || declaring.any { a -> a.origin == Origin.JAVA && declaring.none { it !== a && a.ancestry.containsKey(it) } }
    }

    /** A property of the class that hides the field of Java from other code. */
    private fun shadowed(p: PropertySymbol, dispatch: Expr?) {
        if (p.origin != Origin.JAVA || p.isStatic || p.javaGetter != null || dispatch == null || !p.hasField) return
        for (t in memberTypes(infer.zonk(dispatch.type))) if (t.symbol.origin != Origin.JAVA) {
            if (t.symbol.companion?.allProperties(p.name)?.isNotEmpty() == true || t.symbol.ancestry.keys.any { it.origin != Origin.JAVA && it.properties(p.name).isNotEmpty() }) decline("Java field shadowed by a property")
        }
    }

    /** Whether the setter takes what the getter gives. Where a subclass has narrowed the getter, a class above it has to pair the two. */
    private fun paired(t: Type, getter: Pair<FunctionSymbol, ClassType>, setter: Pair<FunctionSymbol, ClassType>): Boolean {
        val given = substOf(getter.second)(getter.first.result)
        val taken = substOf(setter.second)(setter.first.params[0].type)
        if (infer.check { infer.equal(given, taken) }) return true
        if (!infer.check { infer.sub(given, taken) }) return false
        return memberTypes(t).flatMap { it.symbol.ancestry.keys }.any { a ->
            a.allFunctions(getter.first.name).any { g -> g.symbol.params.isEmpty() && !g.symbol.isStatic &&
                a.allFunctions(setter.first.name).any { s -> s.symbol.params.size == 1 && !s.symbol.isStatic && s.symbol.typeParams.isEmpty() && infer.check { infer.equal(substOf(g.owner)(g.symbol.result), substOf(s.owner)(s.symbol.params[0].type)) } } }
        }
    }

    /** `x.name` for a Java method `getName`, or one of Kotlin that overrides it. */
    private fun synthetic(receiver: Expr, name: String): Expr? {
        val t = infer.zonk(receiver.type)
        if (mayBeNull(t) || name.isEmpty() || !Character.isJavaIdentifierStart(name[0]) || memberTypes(t).none { it.symbol.reachesJava }) return null
        // A getter comes before the component of a record.
        val component = memberTypes(t).any { m -> m.symbol.ancestry.keys.any { it is JavaClass && name in it.components } } && members(t, "get" + name.replaceFirstChar { it.uppercaseChar() }) { c, n -> c.allFunctions(n) }.none { (f) -> f.params.isEmpty() }
        if (name[0].isUpperCase() && !component) return null
        // `getVMParameters` and `getVmParameters` give the same property.
        if (!component && module.getters(name).count { g -> g.startsWith("get") && members(t, g) { c, n -> c.allFunctions(n) }.any { (f, _) -> f.origin == Origin.JAVA && f.params.isEmpty() && f.receiver == null && !f.isStatic } } > 1) decline("two getters of one property")
        for (getterName in if (component) listOf(name) else module.getters(name)) {
            val getter = members(t, getterName) { c, n -> c.allFunctions(n) }.firstOrNull { (f, _) ->
                (f.origin == Origin.JAVA || (f.isOverride || f.origin == Origin.KOTLIN) && f.receiver == null) && f.contexts == 0 && f.params.isEmpty() && f.typeParams.isEmpty() && !f.isStatic && !f.isSuspend && f.result != Builtins.unit && canSee(f, receiver)
            } ?: continue
            if (!fromJava(getter.second.symbol, getterName)) continue
            val type = if (throughRaw(getter.first, receiver, getter = true)) rawMember(getter.first.result) else infer.approximate(substOf(getter.second)(getter.first.result), true)
            val setterName = if (component) "" else setMethodName(Name.identifier(getterName)).identifier
            val setter = members(t, setterName) { c, n -> c.allFunctions(n) }.firstOrNull { s ->
                s.first.let { f -> f.receiver == null && f.contexts == 0 && f.params.size == 1 && f.params[0].vararg == null && f.typeParams.isEmpty() && !f.isStatic && !f.isSuspend && canSee(f, receiver) } && paired(t, getter, s)
            }
            val p = PropertySymbol(name)
            p.owner = getter.first.owner
            p.origin = Origin.JAVA
            p.type = getter.first.result
            p.javaGetter = getter.first
            p.javaSetter = setter?.first
            p.isVar = setter != null
            p.jvmOwner = getter.first.jvmOwner
            reached(getter.first, receiver, null)
            return GetProp(p, receiver, null, type).also { it.declared = type; it.owner = getter.second }
        }
        return null
    }

    private fun checkUse(s: CallableSymbol, dispatch: Expr? = null) {
        if (s is FunctionSymbol && s.origin == Origin.SOURCE && s.typeParams.isNotEmpty() && s.run { result; localResult }) {
            if (s.isOverride || here < 0 || here != received) decline("local class as the type of a generic declaration")
            hidden = here
        }
        s.complete()
        module.checkUse(file, if (here >= 0) here else root, module.needs(s, inherited = s.owner != null && dispatch?.let { infer.zonk(it.type).classType?.symbol }.let { it != null && it !== s.owner }))
    }

    /** Refuses types that the code at [n] cannot use, which come from code that can. */
    private fun checkUse(types: List<Type>, n: Int) {
        if (!file.optsInWithin) return
        val needed = ArrayList<String>().also { for (t in types) markers(infer.zonk(t), it) }
        if (needed.isNotEmpty()) module.checkUse(file, n, Needs(emptyList(), needed))
    }

    private fun checkAccessor(p: PropertySymbol, setter: Boolean) {
        val needed = module.accessorNeeds(p, setter)
        if (needed.isNotEmpty()) module.checkUse(file, if (here >= 0) here else root, Needs(needed, emptyList()))
    }

    private fun checkUse(c: ClassSymbol) = checkMarkers(c.optIn)
    private fun checkUse(a: AliasSymbol) = checkMarkers(a.optIn)
    private fun checkMarkers(markers: List<String>) {
        if (markers.isNotEmpty()) module.checkUse(file, if (here >= 0) here else root, Needs(emptyList(), markers))
    }

    /** The expression that is being resolved. */
    private var here = -1

    override fun readProperty(p: PropertySymbol, owner: ClassType?, dispatch: Expr?, receiver: Expr?, called: Boolean): Expr {
        checkUse(p, dispatch)
        checkAccessor(p, setter = false)
        shadowed(p, dispatch)
        existing(dispatch)
        reached(p, dispatch, receiver)
        if (limits().limited) { copied(p); ofPrivate(p, dispatch); signature(dispatch) }
        if (pending.isNotEmpty() && readsNow() && pending.any { it(p) }) decline("property used before it is initialized")
        if (p.owner == null && p.file === file && initializing >= 0 && constructing == null && (p.hasField || p.delegated) && p.node >= initializing && readsNow() && !isKnown(p)) decline("property must be initialized")
        p.enumEntry?.let { enum ->
            // Inside its own body an entry is `this`, since the constant is not set before the constructor ends.
            val entry = (enum as? SourceClass)?.entryClasses?.get(p.name)
            if (entry != null) generateSequence(scope) { it.parent }.firstOrNull { it is ClassScope && it.symbol === entry && !it.static }?.let { s -> implicitThis(s)?.let { return it.also { e -> e.type = p.type } } }
        }
        if (receiver != null) return extensionRead(p, owner, dispatch, receiver) ?: decline("extension property receiver")
        if (p.explicitField && p.origin == Origin.SOURCE && dispatch !is SuperRef) {
            if (assigning) decline("value reassigned")
            if (readsNow() && initializing in 0..p.node && (constructing?.let { p.owner === it && dispatch is ThisRef } ?: (p.owner == null && p.file === file))) decline("property must be initialized")
            if (canSee(p, dispatch, Visibility.PRIVATE)) {
                if (inlined != null) decline("explicit backing field in an inline function")
                val field = file.bodies.explicitField(p)
                if (module.ownOnly(field) && (dispatch as? ThisRef)?.owner !== p.owner) decline("private to this")
                if (reach() == 0) return readField(field, owner, dispatch)
            }
        }
        if (p.origin == Origin.JAVA && dispatch != null && throughRaw(p, dispatch, p.javaGetter != null)) return GetProp(p, dispatch, null, rawMember(p.type)).also { it.declared = it.type; it.owner = owner }
        val exact = if (owner == null) p.type else substOf(owner)(p.type)
        val declared = infer.approximate(exact, true)
        expand(p)
        val e = GetProp(p, dispatch, null, declared, dispatch is SuperRef)
        e.declared = declared
        e.owner = owner
        if (p.contexts > 0) {
            if (dispatch is SuperRef) decline("super property with context parameters")
            e.contexts = p.contextParams.map { contextValue(if (owner == null) it.type else substOf(owner)(it.type)) ?: decline("no value for the context parameter of a property") }
        }
        val c = constructing
        val own = c != null && p.owner === c && isBuilt(dispatch, c) && !isKnown(p)
        if (own && p.origin == Origin.SOURCE && p.hasField && p.param == null && !p.initialized() && !p.isLateinit &&
            (frame === constructingFrame || readsNow()) && !p.customGetter && p !in flow.assigned && p.node >= 0) { if (assigning) return e else if (called || ahead == null) e.unset = true else ahead!!.add(p) }
        if (own && p.param == null && (p.hasField && p.initialized() || p.delegated) && p.node >= initializing && initializing >= 0 && readsNow()) e.unset = true
        // Its `invoke` can still turn out not to be the function that a call wants.
        if (e.unset && !called) decline("property must be initialized")
        ofNothing(declared)
        promised(p, e, if (owner == null) Subst.NONE else substOf(owner))
        key(e)?.let { e.type = refine(it, declared) }
        if (e.type === declared) capturing(e, exact)
        return e
    }

    /** Whether the property is a constant, which only the value of another constant cannot use before its declaration. */
    private fun isKnown(p: PropertySymbol): Boolean =
        p.isConst && !(initializing in 0 until Int.MAX_VALUE && ast.kind(initializing) == PROPERTY && ast.has(ast.child(initializing, MODIFIER_LIST), KW_CONST))

    /** Whether the expression is the instance of [c] whose constructor code is being resolved, for an object also by its name. */
    private fun isBuilt(e: Expr?, c: SourceClass): Boolean = e is ThisRef || (e as? ObjectRef)?.symbol === c

    private fun readField(field: PropertySymbol, owner: ClassType?, dispatch: Expr?): Expr {
        val type = if (owner == null) field.type else infer.approximate(substOf(owner)(field.type), true)
        val e = GetProp(field, dispatch, null, type)
        e.declared = type
        e.owner = owner
        key(e)?.let { e.type = refine(it, type) }
        return e
    }

    var initializing = -1

    /** Collects the properties of the instance that an initializer reads which is resolved before the code in front of it. */
    var ahead: HashSet<PropertySymbol>? = null

    /** Set while the target of an assignment resolves, which reads nothing. */
    private var assigning = false

    // ---- expressions ----

    /**
     * Resolves one expression. A [dependent] one can leave its type variables
     * and lambdas to the call it is an argument of. [expected] is a hint: the
     * caller still checks the result.
     */
    private fun resolve(n: Int, expected: Type?, dependent: Boolean, statement: Boolean = false): Expr {
        val around = here
        here = n
        val e = expression(n, expected, dependent, statement)
        here = around
        if (e.line == 0) e.line = lineOf(n)
        if (e.type.isClass("kotlin/Nothing") && !e.type.nullable && e !is Deferred) flow = flow.end()
        if (limits().limited && e !is Deferred) copied(infer.zonk(e.type))
        return e
    }

    /** The line of an expression. A call is on the line of its name, and not on that of what it is called on. */
    private fun lineOf(n: Int): Int = ast.line(ast.start(if (ast.kind(n) == DOT_QUALIFIED_EXPRESSION || ast.kind(n) == SAFE_ACCESS_EXPRESSION) ast.last(n) else n))

    private fun expression(n: Int, expected: Type?, dependent: Boolean, statement: Boolean): Expr = when (ast.kind(n)) {
        BLOCK -> block(n, expected, true, dependent)
        PARENTHESIZED -> resolve(ast.last(n), expected, dependent).also { if (it is Qualifier && it.symbol == null) decline("package in parentheses") }
        REFERENCE_EXPRESSION -> named(ast.name(n)) ?: decline("unresolved reference: ${ast.name(n)}")
        INTEGER_CONSTANT -> integer(ast.raw(n))
        FLOAT_CONSTANT -> floating(ast.raw(n))
        BOOLEAN_CONSTANT -> Const(ast.raw(n) == "true", Builtins.boolean)
        CHARACTER_CONSTANT -> Const(character(ast.raw(n)), Builtins.char)
        NULL -> Const(null, Builtins.nothingOrNull)
        STRING_TEMPLATE -> template(n)
        CALL_EXPRESSION -> call(n, null, expected, dependent)
        DOT_QUALIFIED_EXPRESSION -> select(n, expected, dependent)
        SAFE_ACCESS_EXPRESSION -> selected[n] ?: safe(n, expected, dependent)
        ARRAY_ACCESS_EXPRESSION -> if (safeBase(n) >= 0) underSafe(safeBase(n)) { full(n, null) } else {
            val base = full(ast.first(n), null)
            val vars = open.size
            val lambdas = postponed.size
            val list = indices(n).map { CallArg(null, false, argument(it)) }
            finish(choose(operators("get", base), list, null, expected) ?: decline("missing get"), list, expected, dependent, vars, lambdas, null)
        }
        BINARY_EXPRESSION -> binary(n, expected, dependent)
        PREFIX_EXPRESSION -> prefix(n, expected)
        POSTFIX_EXPRESSION -> postfix(n, expected, dependent)
        BINARY_WITH_TYPE -> cast(n)
        IS_EXPRESSION -> {
            val value = full(ast.first(n), null)
            isTest(value, module.typeOfErased(file, ast.child(n, TYPE_REFERENCE), scope, value), ast.kind(ast.first(ast.child(n, OPERATION_REFERENCE))) == NOT_IS)
        }
        IF -> branching(statement) { conditional(n, expected, dependent, statement) }
        WHEN -> branching(statement) { whenExpression(n, expected, dependent, statement) }
        TRY -> branching(statement) { tryExpression(n, expected, dependent, statement) }
        THROW -> {
            val value = full(ast.last(n), null)
            convertOrDecline(value, Builtins.throwable)
            Throw(value)
        }
        RETURN -> returned(n)
        BREAK, CONTINUE -> jump(n)
        THIS_EXPRESSION -> thisExpression(n)
        LAMBDA_EXPRESSION -> Deferred(n, Builtins.nothing)
        LABELED_EXPRESSION -> labeled(n, expected, dependent, statement)
        ANNOTATED_EXPRESSION -> {
            file.bodies.checkExpression(file, n, scope)
            resolve(ast.last(n), expected, dependent, statement)
        }
        OBJECT_LITERAL -> objectLiteral(n)
        FUNCTION -> {
            val made = anonymousFunction(n, expected)
            val sam = if (dependent) null else interfaceOf(expected)
            if (sam == null) made else SamOrLambda(convertOrDecline(made, sam), infer.zonk(expected!!).with(false))
        }
        CALLABLE_REFERENCE_EXPRESSION -> if (dependent) Deferred(n, Builtins.nothing) else if (interfaceOf(expected) != null) decline("type mismatch") else reference(n, expected) ?: decline("callable reference")
        CLASS_LITERAL_EXPRESSION -> classLiteral(n)
        FOR, WHILE, DO_WHILE -> decline("loop as an expression")
        SUPER_EXPRESSION -> decline("super as a value")
        else -> decline("expression ${kindNames[ast.kind(n)]}")
    }

    private fun integer(raw: String): Expr {
        if (raw.endsWith('_') || raw.contains("_L") || raw.startsWith("0") && raw.length > 1 && (raw[1].isDigit() || '_' in raw.take(3))) decline("malformed literal")
        val long = raw.endsWith('L')
        if (raw.endsWith('u', true) || raw.endsWith("uL", true)) return unsigned(raw.removeSuffix("L").dropLast(1), long)
        val text = raw.removeSuffix("L").replace("_", "")
        val value = when {
            text.startsWith("0x", true) -> text.drop(2).toULongOrNull(16)?.toLong()
            text.startsWith("0b", true) -> text.drop(2).toULongOrNull(2)?.toLong()
            else -> text.toLongOrNull()
        } ?: decline("literal out of range")
        if ((text.startsWith("0x", true) || text.startsWith("0b", true)) && value < 0) decline("literal out of range")
        return Const(value, if (long) Builtins.long else LitType(value))
    }

    private fun unsigned(raw: String, long: Boolean): Expr {
        if (raw.endsWith('_')) decline("malformed literal")
        val text = raw.replace("_", "")
        val value = when {
            text.startsWith("0x", true) -> text.drop(2).toULongOrNull(16)
            text.startsWith("0b", true) -> text.drop(2).toULongOrNull(2)
            else -> text.toULongOrNull()
        } ?: decline("literal out of range")
        return Const(value.toLong(), if (long) Builtins.ulong else LitType(value.toLong(), unsigned = true))
    }

    private fun floating(raw: String): Expr {
        if (raw.indices.any { raw[it] == '_' && !(raw.getOrElse(it - 1) { ' ' }.let { c -> c.isDigit() || c == '_' } && raw.getOrElse(it + 1) { ' ' }.let { c -> c.isDigit() || c == '_' }) }) decline("malformed literal")
        val text = raw.replace("_", "")
        if (text.endsWith('f', true)) {
            val f = text.dropLast(1).toFloatOrNull() ?: decline("malformed literal")
            if (f.isInfinite() || f == 0f && text.dropLast(1).substringBefore('e').substringBefore('E').any { it in '1'..'9' }) decline("literal out of range")
            return Const(f, Builtins.float)
        }
        val d = text.toDoubleOrNull() ?: decline("malformed literal")
        if (d.isInfinite() || d == 0.0 && text.substringBefore('e').substringBefore('E').any { it in '1'..'9' }) decline("literal out of range")
        return Const(d, Builtins.double)
    }

    private fun character(raw: String): Char {
        if (raw.length < 3 || !raw.endsWith('\'')) decline("malformed character")
        val text = raw.substring(1, raw.length - 1)
        if (text.length == 1 && text[0] != '\\') return text[0]
        if (text.length < 2 || text[0] != '\\') decline("malformed character")
        return escape(text).also { if (text.length != (if (text[1] == 'u') 6 else 2)) decline("malformed character") }
    }

    private fun template(n: Int): Expr {
        val parts = ArrayList<Expr>()
        val text = StringBuilder()
        fun flush() {
            if (text.isNotEmpty()) parts.add(Const(text.toString(), Builtins.string))
            text.clear()
        }
        ast.each(n) { part ->
            when (ast.kind(part)) {
                // The parser already took account of the number of signs.
                STRING_INTERPOLATION_PREFIX, INTERPOLATION_PREFIX -> Unit
                LITERAL_STRING_TEMPLATE_ENTRY -> text.append(ast.raw(part))
                ESCAPE_STRING_TEMPLATE_ENTRY -> text.append(escape(ast.raw(part)))
                SHORT_STRING_TEMPLATE_ENTRY, LONG_STRING_TEMPLATE_ENTRY -> {
                    flush()
                    parts.add(full(ast.last(part), null).also { if (it.type.classType?.symbol?.id == "kotlin/Unit" && it !is ObjectRef) Unit })
                }
                else -> decline("template ${kindNames[ast.kind(part)]}")
            }
        }
        if (parts.isEmpty()) return Const(text.toString(), Builtins.string)
        flush()
        return Concat(parts)
    }

    private fun thisExpression(n: Int): Expr {
        val label = label(n)
        unambiguous(label)
        var s: Scope? = scope
        while (s != null) {
            if (s is ReceiverScope) { if (label == null || s.label == label) return readLocal(s.local) }
            else if (s is ClassScope && (if (label == null) !s.static || s.symbol.isObject else said(s.symbol) == label && !s.static)) implicitThis(s)?.let { return it }
            s = s.parent
        }
        decline("unresolved this")
    }

    /** The name of a class in the source, which for a local one is not that of the symbol. */
    private fun said(c: ClassSymbol): String = (c as? SourceClass)?.localName ?: c.name

    private fun unambiguous(label: String?) {
        if (label != null && generateSequence(scope) { it.parent }.mapNotNullTo(HashSet<Any>()) { s -> s.takeIf { s is ReceiverScope && s.label == label } ?: (s as? ClassScope)?.symbol?.takeIf { said(it) == label && (!s.static || it.isObject) } }.size > 1) decline("ambiguous label")
    }

    private fun labeled(n: Int, expected: Type?, dependent: Boolean, statement: Boolean): Expr {
        val label = label(n)
        val target = ast.last(n)
        return when (ast.kind(target)) {
            FOR -> forLoop(target, label)
            WHILE, DO_WHILE -> whileLoop(target, label)
            else -> resolve(target, expected, dependent, statement)
        }
    }

    private fun isTest(value: Expr, target: Type, negated: Boolean): Expr {
        if (limits().limited) copied(target)
        if (target.classType?.symbol?.let { hiddenArguments(it) } == true) decline("test of an erased type")
        val e = Is(value, target, negated)
        settle(value)
        // What a smart cast adds to the type does not make the test an error.
        val t = when (value) { is GetLocal -> value.local.type; is GetProp -> value.declared ?: value.type; else -> value.type }
        fun check(t: Type) { if (!t.isClass("kotlin/Nothing") && incompatible(t, target)) decline("impossible type test") }
        if (building(t)) later { check(infer.zonk(t)) } else check(t)
        val k = key(value, read = false)
        var learned = flow.learn(k, target)
        if (!admitsNull(target)) learned = nonNull(value, learned)
        val other = if (target == Builtins.any && !admitsNull(value.type)) flow.learn(k, Builtins.nothing) else flow
        if (negated) { e.yes = other; e.no = learned } else { e.yes = learned; e.no = other }
        return e
    }

    /** Whether the class is one of a body whose type parameters it can mention, which no value of it tells. */
    private fun hiddenArguments(c: ClassSymbol): Boolean {
        val local = generateSequence(c) { it.outer }.firstOrNull { it is SourceClass && it.home != null } as SourceClass? ?: return false
        return generateSequence(local.outside) { it.parent }.any { s -> s is ParamScope && s.params.isNotEmpty() || s is ClassScope && s.symbol.params.isNotEmpty() && !s.static }
    }

    /** Final classes that no value can share. K2 reports most uses of such a test or comparison. */
    private fun incompatible(a: Type, b: Type): Boolean {
        val x = memberTypesOf(a)
        val y = memberTypesOf(b)
        return x.any { p -> y.any { q -> disjoint(p.symbol, q.symbol) } }
    }

    private fun disjoint(a: ClassSymbol, b: ClassSymbol): Boolean {
        if (a.ancestry.containsKey(b) || b.ancestry.containsKey(a)) return false
        if (!a.isInterface && !b.isInterface) return true
        val closed = if (a.isInterface) b else a
        return closed.modality == Modality.FINAL
    }

    private fun memberTypesOf(t: Type): List<ClassType> = infer.zonk(t).let { if (it is VarType) emptyList() else memberTypes(it) }

    /** The type of the cast around the expression at hand. */
    private var casting: Type? = null

    /** Of all functions only one like `fun <T> find(id: Int): T` learns from a cast what its type argument is. */
    private fun learnsFromCast(fn: FunctionSymbol): Boolean {
        val p = fn.typeParams.singleOrNull() ?: return false
        val s = Subst.of(listOf(p), listOf(Builtins.unit))
        return (fn.result as? ParamType)?.param === p && fn.params.none { s(it.type) != it.type } && fn.receiver.let { it == null || s(it) == it }
    }

    private fun cast(n: Int): Expr {
        val before = casting
        val short = module.typeWithout(file, ast.last(n), scope)
        val declared = if (short == null) written(ast.last(n)) else null
        val safe = ast.kind(ast.first(ast.child(n, OPERATION_REFERENCE))) == AS_SAFE
        casting = if (declared is ClassType) ClassType(declared.symbol, declared.args, declared.nullable, declared.ext, contexts = declared.contexts) else declared?.let { it.with(!it.nullable).with(it.nullable) }
        val value = full(ast.first(n), if (ast.kind(ast.first(n)) == CALLABLE_REFERENCE_EXPRESSION) null else casting)
        casting = before
        val target = declared ?: completed(short!!, value).with(ast.has(ast.last(n), NULLABLE_TYPE))
        // A literal keeps its own type, so that `1 as Long` fails.
        (value.type as? LitType)?.let { convertOrDecline(value, it.default()) }
        val k = key(value, read = false)
        val e = Cast(value, target, safe, if (safe) target.with(true) else target)
        if (!safe) flow = flow.learn(k, target).let { if (admitsNull(target)) it else nonNull(value, it) }
        return e
    }

    /** Whether the code at hand is part of an expression with branches. */
    private var branched = false

    private inline fun branching(statement: Boolean, resolve: () -> Expr): Expr {
        val outer = branched
        branched = !statement
        return resolve().also { branched = outer }
    }

    private fun conditional(n: Int, expected: Type?, dependent: Boolean, statement: Boolean): Expr {
        if (statement || !lacksElse(n)) return branches(n, expected, dependent, statement)
        if (n !in tails) decline("if without else as a value")
        if (!ast.has(n, KW_ELSE)) return Block(listOf(branches(n, null, false, true)), Builtins.unit)
        // In K2 the values of such a chain count for its type, but what it gives is always `Unit`.
        val e = branches(n, expected, dependent, false)
        return Cast(Block(listOf(Discard(e)), Builtins.unit), e.type, false, e.type)
    }

    private fun branches(n: Int, expected: Type?, dependent: Boolean, statement: Boolean): Expr {
        val condition = conditionOf(n)
        val before = flow
        val then = ast.child(n, THEN)
        val other = ast.child(n, ELSE)
        val otherwise = ast.has(n, KW_ELSE)
        val asValue = !statement && otherwise
        flow = condition.yes ?: before
        val a = branch(ast.first(then), expected, asValue, dependent)
        val afterA = flow
        flow = condition.no ?: before
        val b = if (otherwise) branch(ast.first(other), expected, asValue, dependent) else null
        flow = afterA.join(flow)
        val type = if (!asValue) (if (flow.dead) Builtins.nothing else Builtins.unit) else joined(listOf(a, b!!), expected)
        val e = If(condition, a, b, type).also { it.asked = expected != null && !expected.mentionsVar() }
        return if (statement || otherwise || flow.dead) e else Block(listOf(e), Builtins.unit)
    }

    private fun branch(n: Int, expected: Type?, asValue: Boolean, dependent: Boolean): Expr {
        if (n < 0) { if (asValue) decline("empty branch"); return Block(emptyList(), Builtins.unit) }
        if (flow.dead && asValue) decline("unreachable value")
        if (ast.kind(n) == BLOCK) return block(n, expected, asValue, dependent)
        return within(LocalScope(scope)) {
            if (asValue && ast.kind(n) == BINARY_EXPRESSION && !isExpression(n)) Block(listOf(Discard(statement(n))), Builtins.unit)
            else if (asValue) { if (!isExpression(n)) decline("statement as a value"); value(n, expected, dependent) } else {
                val from = leaving.size
                Discard(statement(n)).also { if (leaving.size > from && leaving.subList(from, leaving.size).any { always(it, n) }) flow = flow.end() }
            }
        }
    }

    /** The common type of the branches of one expression. */
    private fun joined(branches: List<Expr>, expected: Type?, elvis: Boolean = false): Type {
        val types = branches.map { infer.zonk(it.type) }
        // K2 takes a literal beside a type parameter with the bound `Long` for a Long and then finds it to be an Int.
        if (!elvis && types.any { it is LitType && !it.unsigned } && types.any { it is LitType && it.unsigned || it.classType?.symbol?.id in unsignedIntegers }) decline("literal beside an unsigned number")
        if (types.any { it is LitType } && types.any { t -> t is ParamType && t.param.bounds.any { it.classType?.symbol?.id in integers } }) decline("literal beside a type parameter")
        if (expected != null && !expected.mentionsVar() && types.all { t -> infer.sub(t, expected) }) {
            return if (types.none { it.mentionsVar() }) infer.approximate(infer.joinValues(types), true).let { j -> if (j is InterType || j is LitType) expected else if (infer.check { infer.sub(j, expected) }) j else expected } else expected
        }
        if (types.none { it.mentionsVar() }) return infer.approximate(infer.joinValues(types.map { infer.approximate(it, true) }), true)
        // Leave the choice to the call around the expression.
        val v = InferVar(TypeParam("K", Variance.INV).also { it.bounds = listOf(Builtins.anyOrNull) })
        open.add(v)
        for (t in types) if (!infer.sub(t, v.type)) decline("type mismatch")
        return v.type
    }

    // ---- when ----

    private fun whenExpression(n: Int, expected: Type?, dependent: Boolean, statement: Boolean): Expr = within(LocalScope(scope)) {
        val out = ArrayList<Expr>()
        var subject: Expr? = null
        val property = ast.child(n, PROPERTY)
        if (property >= 0) {
            out.add(localProperty(property))
            subject = readLocal((out[0] as SetLocal).local)
        } else {
            val first = ast.first(n)
            if (first >= 0 && ast.kind(first) != WHEN_ENTRY) {
                var value = full(first, null)
                // K2 compares the hash of a string that Java promises, and so finds a null at once.
                if (value.type.let { it is FlexType && !admitsNull(it) && it.lower == Builtins.string }) {
                    val conditions = ast.children(n, WHEN_ENTRY).filter { !ast.has(it, KW_ELSE) }.flatMap { ast.children(it, WHEN_CONDITION_WITH_EXPRESSION) + ast.children(it, WHEN_CONDITION_IS_PATTERN) + ast.children(it, WHEN_CONDITION_IN_RANGE) }
                    if (conditions.any { ast.kind(it) != WHEN_CONDITION_WITH_EXPRESSION || ast.kind(ast.last(it)) != STRING_TEMPLATE || ast.children(ast.last(it), LONG_STRING_TEMPLATE_ENTRY).isNotEmpty() || ast.children(ast.last(it), SHORT_STRING_TEMPLATE_ENTRY).isNotEmpty() }) decline("when over a string of Java")
                    if (conditions.isNotEmpty()) value = NotNull(value, Builtins.string)
                }
                subject = temp(value, out)
                // Nothing checks a value that Java promises before a condition looks at it.
                (subject as? GetLocal)?.let { if (it !== value && value.type is FlexType) { it.local.type = value.type; it.type = value.type } }
                (subject as? GetLocal)?.let { if (it !== value) implies(it.local, value, true) }
            }
        }
        val tail = whenEntries(n, subject, expected, dependent, statement)
        out.add(tail)
        if (out.size == 1) tail else Block(out, tail.type).also { it.yes = tail.yes; it.no = tail.no }
    }

    private fun whenEntries(n: Int, subject: Expr?, expected: Type?, dependent: Boolean, statement: Boolean): Expr {
        val entries = ast.children(n, WHEN_ENTRY)
        val conditions = ArrayList<Expr?>()
        val bodies = ArrayList<Expr>()
        val subjectKey = subject?.let { key(it) } ?: (subject as? GetLocal)?.local
        val covered = Coverage()
        val hasElse = entries.isNotEmpty() && ast.has(entries.last(), KW_ELSE) && !ast.has(entries.last(), WHEN_ENTRY_GUARD)
        val exhaustive = hasElse || subject != null && exhaustive(n, entries.filter { !ast.has(it, WHEN_ENTRY_GUARD) }, subject, covered)
        val asValue = !statement
        if (asValue && !exhaustive) return if (n in tails) Block(listOf(whenEntries(n, subject, null, false, true)), Builtins.unit) else decline("when is not exhaustive")
        if (statement && !exhaustive && subject != null && mustBeExhaustive(subject.type)) decline("when is not exhaustive")
        var out: Flow? = null
        for ((i, entry) in entries.withIndex()) {
            val guard = ast.child(entry, WHEN_ENTRY_GUARD)
            if (guard >= 0 && (subject == null || (entry + 1 until ast.next(entry)).count { ast.parent(it) == entry && ast.kind(it) in conditionKinds } > 1)) decline("when guard")
            val body = ast.last(entry)
            if (ast.has(entry, KW_ELSE)) {
                if (guard >= 0) conditions.add(guard(guard)) else {
                if (i != entries.lastIndex) decline("else is not last")
                conditions.add(null)
                }
            } else {
                var condition: Expr? = null
                for (c in entry + 1 until ast.next(entry)) {
                    if (ast.parent(c) != entry || c == body || c == guard) continue
                    if (ast.kind(c) == ARROW) break
                    val before = flow
                    if (condition != null) flow = condition.no ?: flow
                    val test = whenCondition(c, subject, subjectKey)
                    condition = if (condition == null) test else Logic(false, condition, test).also {
                        it.yes = (condition.yes ?: before).join(test.yes ?: flow)
                        it.no = test.no ?: flow
                        if (test.type != Builtins.nothing) assignedAlike(it, before.join(flow))
                    }
                }
                if (condition == null) decline("when entry")
                if (guard >= 0) {
                    val before = flow
                    flow = condition.yes ?: before
                    val test = guard(guard)
                    condition = Logic(true, condition, test).also {
                        it.yes = test.yes ?: flow
                        it.no = (condition.no ?: before).join(test.no ?: flow)
                        if (test.type != Builtins.nothing) assignedAlike(it, before.join(flow))
                    }
                }
                conditions.add(condition)
            }
            val start = flow
            val c = conditions.last()
            flow = c?.yes ?: start
            bodies.add(branch(body, expected, asValue, dependent))
            out = out?.join(flow) ?: flow
            flow = c?.no ?: start
        }
        if (!exhaustive) out = out?.join(flow) ?: flow
        flow = out ?: flow
        val type = if (!asValue) (if (flow.dead) Builtins.nothing else Builtins.unit) else joined(bodies, expected)
        var result: Expr? = if (hasElse) null else if (exhaustive) NoMatch(subject?.let { if (it is GetLocal) GetLocal(it.local, it.type) else it }) else null
        for (i in entries.indices.reversed()) {
            val c = conditions[i]
            result = if (c == null) bodies[i] else If(c, bodies[i], result, type).also {
                it.line = ast.line(ast.start(entries[i]))
                it.asked = expected != null && !expected.mentionsVar()
            }
        }
        if (result is If) result.type = type
        return result ?: Block(emptyList(), Builtins.unit)
    }

    /** What has to hold besides the condition of an entry. */
    private fun guard(n: Int): Expr = convertOrDecline(full(ast.last(n), Builtins.boolean), Builtins.boolean)

    private fun whenCondition(c: Int, subject: Expr?, k: Any?): Expr {
        fun again(): Expr = when (subject) {
            is GetLocal -> readLocal(subject.local).also { e -> k?.let { e.type = refine(it, e.type) } }
            null -> decline("when condition without a subject")
            else -> subject
        }
        return when (ast.kind(c)) {
            WHEN_CONDITION_WITH_EXPRESSION -> {
                val inner = ast.last(c)
                if (subject != null) unclear(inner)
                if (subject == null) full(inner, Builtins.boolean).let { convertOrDecline(it, Builtins.boolean) }
                else equality(again(), full(inner, null), false, false, inner)
            }
            WHEN_CONDITION_IS_PATTERN -> {
                val value = again()
                isTest(value, module.typeOfErased(file, ast.child(c, TYPE_REFERENCE), scope, value), ast.has(c, NOT_IS))
            }
            WHEN_CONDITION_IN_RANGE -> {
                val negated = ast.kind(ast.first(ast.child(c, OPERATION_REFERENCE))) == NOT_IN
                unclear(ast.last(c))
                // A literal that `when` looks at has the type that it has alone.
                val item = again().also { e -> (infer.zonk(e.type) as? LitType)?.let { e.type = it.default() } }
                contains(full(ast.last(c), null), item, negated)
            }
            else -> decline("when condition")
        }
    }

    /** A comparison or a logical operation needs parentheses where it is compared with a subject. */
    private fun unclear(n: Int) {
        if (ast.kind(n) == IS_EXPRESSION || ast.kind(n) == BINARY_EXPRESSION && ast.kind(ast.first(ast.child(n, OPERATION_REFERENCE))) in unclearOperations) decline("operation as a when condition")
    }

    private val unclearOperations = KindSet(KW_IN, NOT_IN, LT, LTEQ, GT, GTEQ, EQEQ, EXCLEQ, EQEQEQ, EXCLEQEQEQ, ANDAND, OROR)

    private class Coverage

    private fun mustBeExhaustive(t: Type): Boolean {
        val z = infer.zonk(t)
        return memberTypesOf(z).any { it.symbol.kind == ClassKind.ENUM || it.symbol.modality == Modality.SEALED || it.symbol === Builtins.boolean.symbol } || z.isClass("kotlin/Nothing")
    }

    /** Whether conditions on enum entries, objects, types, Boolean and null cover the subject. */
    private fun exhaustive(n: Int, entries: List<Int>, subject: Expr, covered: Coverage): Boolean {
        val t = infer.zonk(subject.type)
        val types = HashSet<ClassSymbol>()
        val values = HashSet<Any?>()
        for (entry in entries) ast.each(entry) { c ->
            when (ast.kind(c)) {
                WHEN_CONDITION_IS_PATTERN -> if (!ast.has(c, NOT_IS)) {
                    val target = module.typeOfErased(file, ast.child(c, TYPE_REFERENCE), scope, subject)
                    (target as? ClassType)?.symbol?.let { types.add(it) }
                    if (admitsNull(target)) values.add(null)
                }
                WHEN_CONDITION_WITH_EXPRESSION -> when (val e = peek(ast.last(c))) {
                    is Const -> values.add(e.value)
                    is GetProp -> e.prop.enumEntry?.let { values.add(e.prop) }
                    is ThisRef -> (e.owner as? SourceClass)?.let { c -> if (c.kind == ClassKind.ENUM_ENTRY) values.addAll(c.outer!!.staticProperties(c.name)) }
                    is ObjectRef -> types.add(e.symbol)
                    else -> Unit
                }
            }
        }
        if (admitsNull(t) && null !in values && (t !is FlexType || mayBeNull(t))) return false
        fun covers(c: ClassSymbol): Boolean = when {
            c.ancestry.keys.any { it in types } -> true
            (c as? SourceClass)?.isExpect == true -> false
            c.kind == ClassKind.ENUM && c.entries.isNotEmpty() -> c.entries.all { it in values }
            c.modality == Modality.SEALED -> c.sealedInheritors?.let { it.isNotEmpty() && it.all(::covers) } == true
            c === Builtins.boolean.symbol -> true in values && false in values
            else -> false
        }
        return memberTypesOf(t).any { covers(it.symbol) }
    }

    /** Resolves a condition only to see which constant, entry or object it names. */
    private fun peek(n: Int): Expr? = when (ast.kind(n)) {
        BOOLEAN_CONSTANT, NULL -> resolve(n, null, false)
        PARENTHESIZED, ANNOTATED_EXPRESSION -> peek(ast.last(n))
        REFERENCE_EXPRESSION, DOT_QUALIFIED_EXPRESSION -> {
            val saved = flow
            val e = if (ast.kind(n) == REFERENCE_EXPRESSION || simplePath(n)) resolve(n, null, false) else null
            flow = saved
            if (e is Qualifier && e.symbol != null && (e.behind != null || e.symbol.isObject || e.symbol.companion != null)) instance(e, true) else if (e is Qualifier) beside(e) ?: e else e
        }
        else -> null
    }

    private fun simplePath(n: Int): Boolean = ast.kind(n) == REFERENCE_EXPRESSION || ast.kind(n) == DOT_QUALIFIED_EXPRESSION && simplePath(ast.first(n)) && ast.kind(ast.last(n)) == REFERENCE_EXPRESSION

    /** K2 does not fit a reference to the type that is asked of a `try`. */
    private fun unadapted(e: Expr) {
        if (e is Block) e.body.lastOrNull()?.let(::unadapted) else if (e.real.let { it is FunctionRef && it.adapted }) decline("adapted reference in a try")
    }

    private fun tryExpression(n: Int, expected: Type?, dependent: Boolean, statement: Boolean): Expr {
        val asValue = !statement
        if (asValue && givesLambda(n) && interfaceOf(expected) != null) decline("lambda in a try for a functional interface")
        val before = flow
        val changed = assignedNames(ast, n)
        val jumps = loops.map { Triple(it, it.broken, it.continued) }
        val body = block(ast.child(n, BLOCK), expected, asValue, dependent).also(::unadapted)
        var out = flow
        val interrupted = before.forgetNames(changed).let { Flow(it.facts, before.assigned, before.touched + out.written, implied = it.implied) }
        val catches = ArrayList<Catch>()
        for (c in ast.children(n, CATCH)) {
            flow = interrupted
            val p = ast.child(ast.child(c, VALUE_PARAMETER_LIST), VALUE_PARAMETER)
            if (ast.has(p, MODIFIER_LIST)) {
                ast.each(ast.child(p, MODIFIER_LIST)) { if (ast.kind(it) != ANNOTATION_ENTRY || annotationName(ast, it) != "Suppress") decline("catch parameter modifier") }
                file.bodies.checkVariable(file, p, scope)
            }
            within(LocalScope(scope)) {
                val type = typeAt(ast.child(p, TYPE_REFERENCE))
                if (type !is ClassType || type.symbol === Builtins.nothing.symbol || !infer.sub(type, Builtins.throwable)) decline("catch type")
                val l = Local(ast.name(p), type, false)
                define(l)
                catches.add(Catch(l, block(ast.child(c, BLOCK), expected, asValue, dependent).also(::unadapted)))
            }
            out = out.join(flow)
        }
        val last = ast.child(n, FINALLY)
        // K2 takes the code behind the loop for reached then.
        if (last >= 0 && loops.any { it.left }) decline("unreachable jump through finally")
        val finally = if (last < 0) null else {
            val done = out
            // Jumps out of the body go through `finally`, and one of its own does not depend on them.
            val left = loops.map { Pair(it.broken, it.continued) }
            for (loop in loops) { loop.broken = null; loop.continued = null }
            flow = Flow(interrupted.facts, before.assigned, interrupted.touched + done.written, implied = interrupted.implied)
            block(ast.child(last, BLOCK), null, false).also {
                val dead = flow.dead
                // No jump out of the `try` gets past a `finally` that does not end.
                for ((i, loop) in loops.withIndex()) {
                    val (broken, continued) = if (dead) Pair(jumps[i].second, jumps[i].third) else left[i]
                    loop.broken = loop.broken?.join(broken) ?: broken
                    loop.continued = loop.continued?.join(continued) ?: continued
                }
                // What a jump knows is lost behind it.
                flow = if (dead) flow else (if (done.dead) Flow(interrupted.facts, done.assigned, done.touched, true, done.written) else done).forgetNames(assignedNames(ast, last)).let { Flow(it.facts, done.assigned + flow.assigned, done.touched + flow.touched, done.dead, implied = it.implied) }
                out = flow
            }
        }
        flow = out
        val type = if (asValue) joined(listOf(body) + catches.map { it.body }, expected) else if (flow.dead) Builtins.nothing else Builtins.unit
        return Try(body, catches, finally, type).also { it.asked = expected != null && !expected.mentionsVar() }
    }

    // ---- selection and calls ----

    private fun select(n: Int, expected: Type?, dependent: Boolean): Expr {
        val left = ast.first(n)
        val right = ast.last(n)
        if (ast.kind(left) == SUPER_EXPRESSION) return superSelect(left, right, expected, dependent)
        val outer = received
        received = left
        val receiver = if (branches(left) || ast.kind(left) == CALLABLE_REFERENCE_EXPRESSION) full(left, null) else resolve(left, null, false)
        received = outer
        if (receiver is Qualifier) {
            if (ast.kind(right) == REFERENCE_EXPRESSION) return qualified(receiver, right)
            if (ast.kind(right) == CALL_EXPRESSION) return call(right, receiver, expected, dependent)
            decline("qualified ${kindNames[ast.kind(right)]}")
        }
        val selected = selector(receiver(selectable(settle(if (receiver is Deferred) full(left, null) else receiver))), right, expected, dependent)
        if (hidden == left && !(selected is GetProp && selected.receiver == null || selected is Call && (selected.receiver == null || selected.fn.receiver is ClassType))) decline("local class as the type of a generic declaration")
        return selected
    }

    /** The receiver that is being resolved, and the last one that is an anonymous object of a generic function. Its class must not get further than that. */
    private var received = -1
    private var hidden = -1

    private fun selector(receiver: Expr, right: Int, expected: Type?, dependent: Boolean): Expr = when (ast.kind(right)) {
        REFERENCE_EXPRESSION -> {
            use = Use(expected, dependent)
            try { selectName(receiver, ast.name(right)) } finally { use = null }
        }
        CALL_EXPRESSION -> call(right, receiver, expected, dependent)
        else -> decline("selector ${kindNames[ast.kind(right)]}")
    }

    private fun safe(n: Int, expected: Type?, dependent: Boolean): Expr {
        val out = ArrayList<Expr>()
        val source = receiver(selectable(full(ast.first(n), null)))
        if (needless(source)) decline("needless null check of a type parameter")
        // The receiver is tested even when its type says it is there, because it can be read before it is initialized.
        if (!admitsNull(source.type) && (source is Const || source is ObjectRef || source is ThisRef || source is New))
            return infer.literally.let { before -> settle(selector(source.also { safeLiteral = it }, ast.last(n), expected, false)).also { if (dependent && infer.literally != before) it.type = guess(it.type) } }.let { e -> Cast(e, orNull(e.type), false, orNull(e.type)) }
        val k = key(source)
        val l = Local("\$safe", source.type, false).also { it.kept = source }
        l.owner = frame
        l.alias = k
        out.add(SetLocal(l, source, declares = true))
        val before = flow
        flow = nonNull(source, flow).learn(l, Builtins.any)
        val inner = GetLocal(l, refine(k, refine(l, l.type)))
        val vars = open.size
        val lambdas = postponed.size
        val selected = selector(inner, ast.last(n), expected, dependent)
        // What the call cannot tell by itself is left to the call around it.
        if (!dependent || !unknown(selected, lambdas) && !promisesLambda(selected, lambdas) && !literal(selected, lambdas)) {
            complete(vars, lambdas)
            settle(selected)
        }
        if (selected.line == 0) selected.line = lineOf(n)
        val after = flow
        flow = before.join(after)
        // What a lambda that is left open can assign is no longer known.
        for (i in lambdas until postponed.size) flow = flow.forgetNames(assignedNames(ast, postponed[i].expr.node))
        val type = orNull(selected.type)
        val test = If(Equals(GetLocal(l, l.type), Const(null, Builtins.nothingOrNull), true, true), selected, Const(null, Builtins.nothingOrNull), type)
        out.add(test)
        // The selector can assign a variable that was not null before it.
        val kept = nonNull(source, before).since(before).filter { (key, t) -> Flow.fixed(key) || t in after.facts[key].orEmpty() }
        return Block(out, type).also { it.safeCall = test; it.captured = selected.captured; it.present = kept + nonNull(selected, before).since(before) }
    }

    /** K2 fails on a second null check of a value whose type is a type parameter. */
    private fun needless(e: Expr): Boolean = infer.zonk(e.type).let { it is ParamType && it.definite && (smart(e) || e is ThisRef) || it is InterType && it.parts.any { part -> part is ParamType } }

    private fun orNull(t: Type): Type = (if (t is LitType) t.default() else t).with(true)

    private fun concrete(c: ClassSymbol, name: String, called: Boolean): Boolean =
        ((if (called) c.allFunctions(name) else emptyList()) + c.allProperties(name)).any { it.symbol.modality != Modality.ABSTRACT && !(c.isInterface && it.symbol.owner === Builtins.any.symbol) }

    private fun superSelect(left: Int, right: Int, expected: Type?, dependent: Boolean): Expr {
        val label = label(left)
        unambiguous(label)
        val classes = generateSequence(scope) { it.parent }.filterIsInstance<ClassScope>().filter { !it.static }.map { it.symbol }
        val c = classes.firstOrNull { label == null || it.name == label } as? SourceClass ?: decline("super outside a class")
        if (reach() == 2 && c.home == null) decline("super in a public inline function")
        val typeNode = ast.child(left, TYPE_REFERENCE)
        val parents = if (typeNode < 0) c.supertypes else {
            val named = module.classifier(ast.name(ast.child(ast.child(typeNode, USER_TYPE), REFERENCE_EXPRESSION)), scope)
            val whole = if (ast.has(ast.child(typeNode, USER_TYPE), TYPE_ARGUMENT_LIST)) written(typeNode) else null
            c.supertypes.filter { it.symbol === named && (whole == null || whole == it) }.ifEmpty { decline("super type") }
        }
        val name = ast.name(if (ast.kind(right) == CALL_EXPRESSION) ast.first(right) else right)
        val withName = parents.filter { p -> if (ast.kind(right) == CALL_EXPRESSION) p.symbol.allFunctions(name).isNotEmpty() || p.symbol.allProperties(name).isNotEmpty() else p.symbol.allProperties(name).isNotEmpty() }
        val real = withName.filter { p -> !(p.symbol === Builtins.any.symbol && withName.size > 1) }
        // Of several parents with the member, the one with code for it counts, unless a parent below it has none.
        val concrete = if (real.size < 2) real else real.filter { p -> concrete(p.symbol, name, ast.kind(right) == CALL_EXPRESSION) }
        val parent = concrete.filter { p -> real.none { it !in concrete && it.symbol.ancestry.containsKey(p.symbol) } }.ifEmpty { real }
            .let { if (it.size > 1) decline("ambiguous super") else it.singleOrNull() } ?: decline("unresolved super member")
        val self = SuperRef(c, parent)
        if (ast.kind(right) == REFERENCE_EXPRESSION) {
            val e = memberProperties(self, name).singleOrNull() as? GetProp ?: synthetic(self, name) as? GetProp ?: decline("unresolved super member")
            if ((e.prop.javaGetter?.modality ?: e.prop.modality) == Modality.ABSTRACT && !hasJavaBody(parent.symbol, e.prop)) decline("abstract super member")
            return GetProp(e.prop, self, null, e.type, true).also { it.declared = e.declared; it.owner = e.owner }
        }
        return callWith(right, only(memberFunctions(self, name, true)), expected, dependent)
    }

    private fun arguments(n: Int): List<CallArg> {
        val args = ArrayList<CallArg>()
        for (a in ast.children(ast.child(n, VALUE_ARGUMENT_LIST), VALUE_ARGUMENT)) {
            val name = ast.child(a, VALUE_ARGUMENT_NAME)
            val spread = ast.has(a, MUL)
            args.add(CallArg(if (name >= 0) ast.name(ast.last(name)) else null, spread, argument(ast.last(a)).also { if (it.line == 0) it.line = ast.line(ast.start(a)) }, node = ast.last(a)))
        }
        for (a in ast.children(n, LAMBDA_ARGUMENT)) {
            var lambda = ast.last(a)
            while (ast.kind(lambda) == LABELED_EXPRESSION || ast.kind(lambda) == ANNOTATED_EXPRESSION) { if (ast.kind(lambda) == ANNOTATED_EXPRESSION && !file.bodies.isComposableLambda(file, lambda, scope)) decline("annotated lambda"); lambda = ast.last(lambda) }
            args.add(CallArg(null, false, Deferred(lambda, Builtins.nothing), true, lambda))
        }
        return args
    }

    private fun call(n: Int, receiver: Expr?, expected: Type?, dependent: Boolean): Expr {
        val callee = ast.first(n)
        if (ast.kind(callee) != REFERENCE_EXPRESSION) {
            val value = full(callee, null).let { if (it is Qualifier) instance(it) else it }
            if (receiver is Qualifier) decline("call of an expression on a class")
            return callWith(n, if (receiver == null) Levels { take -> give(invokeOn(value, null), take) || outer(value, take) || tower().any { it is SelfStep && give(invokeOn(value, valueOf(it)), take) } } else only(invokeOn(value, receiver)), expected, dependent)
        }
        val name = ast.name(callee)
        if (!ast.has(n, VALUE_ARGUMENT_LIST) && !ast.has(n, LAMBDA_ARGUMENT)) decline("type arguments without a call")
        val e = callWith(n, if (receiver is Qualifier) Levels { qualified(receiver, name, it) } else levels(name, receiver), expected, dependent)
        // `2.unaryMinus()` is an `Int`, other than `-2`.
        if (name == "unaryMinus" || name == "unaryPlus") (e.type as? LitType)?.let { e.type = it.default() }
        return e
    }

    private fun qualified(q: Qualifier, name: String, take: Take): Boolean {
        val c = q.symbol
        if (c == null) {
            val found = module.classifier(q.pack!!, name)
            if (give(module.functions(q.pack, name).filter { it.receiver == null && file.sees(it) }.map { Candidate(it, null, null, null) } + constructors(found), take)) return true
            val values = module.properties(q.pack, name).filter { it.receiver == null && file.sees(it) }.map { readProperty(it, null, null, null) }
            if (give(values.flatMap { invokeOn(it, null) }, take)) return true
            for (v in values) if (outer(v, take)) return true
            return invokeObject(found, take)
        }
        if (q.aliased && (c.nested(name) != null || c.alias(name) != null)) decline("nested class by an alias of the outer one")
        if (c.origin == Origin.JAVA && c.nested(name) != null && staticFunctions(c, name).isNotEmpty()) decline("method and class of one name")
        if (give(staticFunctions(c, name).map { Candidate(it, null, null, null) }, take)) return true
        c.nested(name)?.let { if (!it.inner) if (give(constructors(it.also { k -> if (!module.visible(k, scope, file)) decline("invisible class") }), take)) return true }
        c.alias(name)?.let { if (give(constructors(it), take)) return true }
        for (p in staticProperties(c, name)) readProperty(p, null, null, null).let { if (give(invokeOn(it, null), take)) return true; if (outer(it, take)) return true }
        if (invokeObject(c.nested(name)?.takeIf { !it.inner }, take)) return true
        val self = if (c.isObject) c else c.companion
        if (self != null && privateTo(self)) decline("invisible companion")
        return self != null && levels(name, ObjectRef(self)).each(take)
    }

    private fun calleeText(n: Int) = ast.first(n).let { if (ast.kind(it) == REFERENCE_EXPRESSION) ast.name(it) else kindNames[ast.kind(it)] }

    private fun callWith(n: Int, levels: Levels, expected: Type?, dependent: Boolean): Expr {
        val vars = open.size
        val lambdas = postponed.size
        val before = flow
        val args = arguments(n)
        val list = ast.child(n, TYPE_ARGUMENT_LIST)
        val types = if (list < 0) null else ast.children(list, TYPE_PROJECTION).map {
            if (ast.has(it, MUL) || ast.has(it, MODIFIER_LIST)) decline("projected type argument")
            val written = ast.child(it, TYPE_REFERENCE)
            if (ast.raw(written) == "_") INFERRED else written(written)
        }
        // The receiver is read before the arguments, so nothing they reveal about it counts.
        val after = flow
        flow = before
        afterArguments = after
        val applied = choose(levels, args, types, expected) ?: decline("unresolved call: ${calleeText(n)}")
        checkOuterInvoke(applied.candidate, levels)
        // A type argument that is written down is a promise to K2, which null in a type of Java around it breaks.
        if (promised && applied.vars.any { it.loose.isNotEmpty() }) decline("null of Java in the result of a lambda")
        if (types != null && types.any { it !== INFERRED && !admitsNull(it) } && (vars until open.size).any { open[it].loose.isNotEmpty() } && applied.candidate.fn.let { f -> f.origin != Origin.JAVA || f.params.any { mentionsParam(it.type) { true } && !unsaid(it.type) } })
            decline("null of Java for a written type argument")
        afterArguments = null
        flow = after
        if (calleeText(n) == "suspend" && ast.has(n, LAMBDA_ARGUMENT) || applied.candidate.fn.let { it.name == "suspend" && it.origin == Origin.KOTLIN && it.pack == "kotlin" }) suspendModifier(applied.candidate.fn, n, types)
        return finish(applied, args, expected, dependent, vars, lambdas, types)
    }

    /** Java can write to the collection that it gets, so the elements have to fit, unless it gets one that is read-only anyway. */
    private fun checkWrites(given: Type, wanted: Type) {
        if (wanted !is FlexType) return
        val lower = infer.approximate(wanted.lower, true) as? ClassType ?: return
        val upper = wanted.upper as? ClassType ?: return
        if (lower.args.isEmpty() || lower.symbol === upper.symbol || isRaw(wanted)) return
        fun open(t: Type): Type = when (t) {
            is ClassType -> ClassType(t.symbol, t.args.map { if (it.variance == Variance.OUT) Arg(Variance.INV, it.type) else if (it.variance == Variance.STAR) Arg(Variance.INV, Builtins.anyOrNull) else it }, t.nullable, t.ext, contexts = t.contexts)
            is FlexType -> open(t.lower)
            is InterType -> InterType(t.parts.map { open(it) })
            else -> t
        }
        val t = infer.approximate(given, true).let { if (it is FlexType) it.lower else it }
        if (memberTypesOf(t).none { it.symbol.ancestry.containsKey(lower.symbol) }) return
        if (!infer.check { infer.sub(open(t), lower.with(true)) }) decline("elements that Java could replace")
    }

    /** What Java can declare and Kotlin sees in another way. */
    private fun javaCall(fn: FunctionSymbol, a: Applied) {
        val owner = fn.owner ?: return
        val above = a.candidate.dispatch?.let { memberTypesOf(it.type) }.orEmpty().flatMap { it.symbol.ancestry.keys }
        if (fn.params.lastOrNull()?.type?.classType?.isClass("kotlin/coroutines/Continuation") == true && above.any { c -> c !== owner && c.functions(fn.name).any { it.isSuspend } }) decline("Java method for a suspend function")
        // Kotlin calls it `toInt`.
        if (fn.name.endsWith("Value") && fn.params.isEmpty() && above.any { it.id == "kotlin/Number" } && fn.name.removeSuffix("Value") in setOf("byte", "short", "int", "long", "float", "double")) decline("Java name of a conversion")
    }

    /** Whether K2 sees a member through a raw type, that of the value or one that its class extends. The property that a [getter] gives is one of the type itself. */
    private fun throughRaw(member: CallableSymbol, receiver: Expr, getter: Boolean = false): Boolean {
        val t = infer.zonk(receiver.type)
        val owner = member.owner ?: return false
        return !getter && isRaw(t) || t.classType?.symbol?.ancestry?.keys.orEmpty().any { it is JavaClass && it.hasRaw(owner) }
    }

    private fun ofNothing(type: Type) {
        if (infer.zonk(type).let { it is FlexType && it.lower.isClass("kotlin/Nothing") }) decline("nothing but null from Java")
    }

    /** The calls and reads that the value can come from. */
    private fun origins(e: Expr, into: MutableList<Expr> = ArrayList()): List<Expr> {
        when (val x = e.real) {
            is GetLocal -> x.local.kept?.let { origins(it, into) }
            is Block -> x.body.lastOrNull()?.let { origins(it, into) }
            is If -> { origins(x.then, into); x.otherwise?.let { origins(it, into) } }
            is Try -> { origins(x.body, into); for (c in x.catches) origins(c.body, into) }
            is Cast -> origins(x.value, into)
            is NotNull -> origins(x.value, into)
            is Call, is GetProp, is New -> into.add(x)
            else -> {}
        }
        return into
    }

    /**
     * Whether K2 gives the value a type with an unknown type as an argument,
     * for which the type here has the bound. It has it from a receiver, or from
     * what a function takes, with a projection for an invariant parameter.
     */
    private fun hidesUnknown(e: Expr?): Boolean = e != null && origins(e).any { x ->
        fun projected(v: Expr?) = v != null && memberTypesOf(v.type).any { t -> t.args.indices.any { i -> t.args[i].variance != Variance.INV && t.symbol.params[i].variance == Variance.INV } }
        // The array of a `vararg` is none of the arguments.
        fun handed(v: Expr?): Boolean = if (v is ArrayOf) v.items.any(::handed) else projected(v)
        when (x) {
            is Call -> mentionsParam(x.fn.result) { true } && (hidesUnknown(x.dispatch) || hidesUnknown(x.receiver) || x.fn.result !is ParamType && (projected(x.dispatch) || projected(x.receiver) || x.args.any(::handed)))
            is GetProp -> mentionsParam(x.prop.type) { true } && (hidesUnknown(x.dispatch) || hidesUnknown(x.receiver) || x.prop.type !is ParamType && (projected(x.dispatch) || projected(x.receiver)))
            // An inner class knows the type arguments of the instance around it.
            is New -> projected(x.outer) || hidesUnknown(x.outer)
            else -> false
        }
    }

    /** Whether a member takes a covariant parameter of its class, which only `@UnsafeVariance` allows. K2 lets the collections do so. */
    private fun takesCovariant(s: CallableSymbol, taken: List<Type>): Boolean =
        s.origin != Origin.BUILTIN && s.owner?.params.orEmpty().any { p -> p.variance == Variance.OUT && taken.any { mentions(it, p) } }

    /**
     * A value whose type is a type parameter of a projected type is of one
     * unknown type. That counts where a member takes a covariant parameter of
     * its class.
     */
    private fun unsafely(s: CallableSymbol, taken: List<Type>, on: Expr?, owner: ClassType?) {
        if (on == null || !takesCovariant(s, taken)) return
        if (hidesUnknown(on)) decline("member that takes a covariant type parameter")
        fun projected(t: Type?) = t?.classType?.args.orEmpty().any { it.variance != Variance.INV }
        for (e in origins(on)) {
            val (given, from) = when (e) { is Call -> e.fn.result to e.dispatch; is GetProp -> e.prop.type to e.dispatch; else -> continue }
            if (given !is ParamType || from == null || !projected(infer.zonk(from.type))) continue
            val open = infer.zonk(from.type).classType!!.symbol.params.any { p -> p.bounds.any { b -> mentionsParam(b) { it !== p } } } || projected(infer.zonk(on.type))
            for ((i, p) in s.owner!!.params.withIndex()) if (p.variance == Variance.OUT && taken.any { mentions(it, p) } && (open || projected(owner?.args?.getOrNull(i)?.type))) decline("covariant parameter of a captured type")
        }
    }

    /** A parameter that a class inherits under two names has none. */
    private fun renamed(fn: FunctionSymbol, a: Applied, args: List<CallArg>) {
        val owner = fn.owner ?: return
        for (t in memberTypes(infer.zonk(a.candidate.dispatch!!.type))) for (k in t.symbol.ancestry.keys) {
            if (k === owner || owner.ancestry.containsKey(k)) continue
            for (g in k.functions(fn.name)) if (g.visibility != Visibility.PRIVATE && g.params.size == fn.params.size && args.indices.any { args[it].name != null && g.params[a.slots[it]].name != args[it].name }) decline("parameter with two names")
        }
    }

    /** Whether the values of the type are primitive or of a value class. */
    private fun identityless(t: Type): Boolean = when (val z = infer.zonk(t)) {
        is LitType -> true
        is ClassType -> z.symbol.value || z.symbol.id in primitives
        is FlexType -> identityless(z.lower)
        is InterType -> z.parts.any { identityless(it) }
        else -> false
    }

    /** Builds the tree of a chosen call, then completes it unless the call around it will. */
    // The JVM leaves very long methods to its interpreter, so what only checks a call is not part of [finish].

    /** Checks that the call may use the function and its receivers. */
    private fun allowed(fn: FunctionSymbol, a: Applied, args: List<CallArg>, types: List<Type>?) {
        checkUse(fn, a.candidate.dispatch)
        a.candidate.alias?.let(::checkUse)
        if (file.optsInWithin) (if (here >= 0) here else root).let { n -> later { checkUse(a.vars.map { it.type } + a.candidate.owner?.args.orEmpty().map { it.type } + listOfNotNull(a.candidate.receiver?.type), n) } }
        if (fn.origin == Origin.JAVA && (fn.typeParams.isNotEmpty() || fn.params.any { it.type.classType?.args.orEmpty().isNotEmpty() }) && a.candidate.dispatch?.let { isRaw(infer.zonk(it.type)) } == true) decline("generic method of a raw type")
        existing(a.candidate.dispatch)
        existing(a.candidate.receiver)
        if (unset(a.candidate.dispatch) || unset(a.candidate.receiver)) decline("property must be initialized")
        reached(fn, a.candidate.dispatch, a.candidate.receiver)
        if (limits().limited) {
            copied(fn, a.candidate.viaSuper)
            ofPrivate(fn, a.candidate.dispatch)
            signature(a.candidate.dispatch)
            fn.params.forEach { copied(it.type) }
            if (fn.visibility != Visibility.LOCAL && generateSequence(fn.owner) { it.outer }.none { it is SourceClass && it.home != null }) (listOfNotNull(fn.receiver, fn.result) + fn.typeParams.flatMap { it.bounds }).forEach { copied(it) }
        }
        if (fn.isConstructor && !a.candidate.viaSuper) {
            if (fn.owner!!.kind == ClassKind.ENUM) decline("enum constructor call")
            if (fn.visibility == Visibility.PROTECTED && enclosing().none { inside(it, fn.owner!!) }) decline("protected constructor call")
        }
        (a.candidate.dispatch as? GetLocal)?.local?.let { l -> if (l.inlineable && l.param?.crossinline == false && !inlineUpTo(l.owner as Frame)) decline("inline parameter used in a lambda that is not inlined") }
        if (fn.owner == null && fn.name == "synchronized" && fn.pack == "kotlin" && args.any { it.expr !is Deferred && identityless(it.expr.type) }) decline("lock on a value without identity")
        if (args.any { it.name != null } && a.candidate.dispatch != null) renamed(fn, a, args)
        if (types != null && a.candidate.invoke && a.candidate.dispatch.let { it is GetProp && it.prop.typeParams.isNotEmpty() }) decline("type arguments behind a generic property")
        if (fn.origin == Origin.JAVA) javaCall(fn, a)
        if (nesting && mixed(args.filter { it.expr !is Deferred }.map { it.expr.type })) decline("two builders in one call")
        if (fn.typeParams.isNotEmpty() && fn.receiver !is ParamType && a.candidate.receiver?.let { infer.zonk(it.type) }.let { it != null && !it.nullable && it.isClass("kotlin/Nothing") }) decline("generic call on Nothing")
        // K2 finds Nothing for `out E` from a type parameter that is still open and has a bound that names it.
        for ((i, slot) in a.slots.withIndex()) if (slot >= 0 && fn.params[slot].let { p -> p.vararg?.takeIf { !args[i].spreads(p) } ?: p.type }.classType?.args.orEmpty().any { it.variance == Variance.OUT && it.type is ParamType } &&
            variables(infer.zonk(args[i].expr.type)).any { v -> v.param.bounds.any { b -> mentions(b, v.param) } }) decline("projection of an open type")
        if (fn.intrinsic == "sam") single(fn.result.classType!!.symbol)?.let { checkUse(it.symbol) }
    }

    private fun unset(e: Expr?): Boolean = e?.real.let { it is GetProp && it.unset || it is GetLocal && it.local.ahead }

    /** Whether Java says nothing about null where the type names a type parameter. */
    private fun unsaid(t: Type): Boolean = when (t) {
        is FlexType -> t.lower.let { if (it is ClassType) unsaid(it) else mentionsParam(it) { true } && t.upper.nullable }
        is ClassType -> t.args.any { it.variance != Variance.STAR && unsaid(it.type) }
        else -> false
    }

    /** Checks the arguments and the type arguments of the call. */
    private fun given(fn: FunctionSymbol, a: Applied, args: List<CallArg>, types: List<Type>?) {
        // K2 takes such a type argument at its word, though Java leaves open whether the parameter with this type can be null.
        if (types != null && fn.origin == Origin.JAVA && types.any { it !== INFERRED && !admitsNull(it) } && fn.typeParams.any { it.nullness != null } && fn.params.any { unsaid(it.type) })
            decline("type argument for a bound of Java that says something about null")
        if (types != null && fn.origin != Origin.JAVA) for ((i, arg) in args.withIndex()) {
            val t = fn.params[a.slots[i]].type.classType ?: continue
            val lambda = arg.expr as? Deferred ?: continue
            if (t.symbol.origin == Origin.JAVA && samType(t)?.args?.last()?.type.let { r -> ((if (r is FlexType) r.lower else r) as? ParamType)?.param.let { it in fn.typeParams || it in fn.owner?.params.orEmpty() } } && (if (fn.isConstructor) fn.owner!!.params else fn.typeParams).withIndex().any { (i, p) -> mentions(t, p) && !admitsNull(a.typeArgs[i]) }) {
                lambda.definite = true
                if (ast.kind(lambda.node) == CALLABLE_REFERENCE_EXPRESSION) later {
                    val e = (lambda.actual ?: decline("null for an interface of Java with explicit type arguments")).let { if (it is SamWrap) it.value else it }
                    val given = (if (e is FunctionRef) e.call.type else (e as? PropertyRef)?.prop?.type)?.let { infer.zonk(it) }.let { if (it is FlexType) it.lower else it }
                    // What a generic function gives follows from what is asked of it.
                    val follows = (e as? FunctionRef)?.fn?.let { f -> (f.result as? ParamType)?.let { !it.nullable && it.param in f.typeParams } } == true
                    if (given == null || admitsNull(given) && !follows) decline("null for an interface of Java with explicit type arguments")
                }
            }
        }
        for ((i, arg) in args.withIndex()) if ((fn.params[a.slots[i]].let { it.vararg ?: it.type } as? ParamType)?.param.let { it in fn.typeParams || fn.isConstructor && it in fn.owner!!.params }) (arg.expr as? Deferred)?.let { e ->
            if (ast.kind(e.node) == CALLABLE_REFERENCE_EXPRESSION) later { if (e.actual.let { it is FunctionRef && it.adapted }) decline("adapted reference for a type parameter") }
        }
        unsafely(fn, fn.params.map { it.type }, a.candidate.dispatch, a.candidate.owner)
        onlyInput(fn, a, args)
        for (p in fn.params) p.vararg?.let { v ->
            // `bounded<Nothing>()` makes an array of another type than the function takes.
            if (v is ParamType && v.param.bounds.any { it != Builtins.anyOrNull && it != Builtins.any }) later { if (infer.zonk(a.subst(v)).isClass("kotlin/Nothing")) decline("vararg of Nothing") }
        }
        if (types == null || INFERRED in types) { fn.result; if (fn.typeParams.any { it.named }) decline("not enough information to infer a type") }
        reified(fn, a)
        fn.owner?.let { if (fn.isConstructor && it.modality != Modality.FINAL && it.modality != Modality.OPEN && it.kind != ClassKind.ANNOTATION && !a.candidate.viaSuper) decline("instance of an abstract class") }
    }

    private fun finish(a: Applied, args: List<CallArg>, expected: Type?, dependent: Boolean, vars: Int, lambdas: Int, types: List<Type>?): Expr {
        val fn = a.candidate.fn
        if (a.candidate.viaSuper && fn.modality == Modality.ABSTRACT && !hasJavaBody((a.candidate.dispatch!!.type as ClassType).symbol, fn)) decline("abstract super member")
        if (expected != null && expected === casting && !learnsFromCast(fn)) return finish(a, args, null, dependent, vars, lambdas, types)
        allowed(fn, a, args, types)
        given(fn, a, args, types)
        open.addAll(a.vars)
        val extra = if (a.candidate.invoke && a.candidate.receiver != null && fn.receiver == null) 1 else 0
        val values = arrayOfNulls<Expr>(fn.params.size)
        for ((i, e) in a.contexts.withIndex()) { existing(e); values[i] = e }
        if (extra == 1) values[a.contexts.size] = a.candidate.receiver
        val varargs = HashMap<Int, ArrayList<CallArg>>()
        val written = ArrayList<Int>()
        for ((i, arg) in args.withIndex()) {
            val slot = a.slots[i]
            val p = fn.params[slot]
            if (slot !in written) written.add(slot)
            val e = arg.expr
            var wanted = a.paramTypes[slot]
            if (p.vararg != null) {
                varargs.getOrPut(slot) { ArrayList() }.add(arg)
                if (!arg.spreads(p)) wanted = a.subst(p.vararg)
            }
            if (e is GetLocal && e.local.inlineable && e.local.param?.crossinline == false && p.crossinline && fn.isInline) decline("inline parameter passed as crossinline")
            if (e is LambdaExpr && infer.zonk(wanted).let { it is VarType && it.v.uppers.any { u -> u is ClassType && u.symbol is FunctionClass } }) decline("anonymous function for a bounded parameter")
            if (e is Deferred) {
                // K2 resolves a lambda that a lambda returns at another time then.
                if (types != null && INFERRED in types && functionType(infer.zonk(wanted), null)?.args?.last()?.type?.let { infer.zonk(it) }.let { it is ClassType && it.symbol is FunctionClass && it.mentionsVar() }) decline("inferred type argument with a lambda that returns a lambda")
                val inlined = expands(fn, slot)
                val once = inPlace(fn, slot)
                // Nothing that is assigned after the lambda is made counts as assigned in it.
                if (!inlined) assigned(args.subList(i + 1, args.size)).let { names ->
                    if (once > 0 && names.isNotEmpty()) decline("assignment after a lambda that runs in place")
                    if (names.isNotEmpty() && flow.touched.any { it is Local && it.uninitialized && it.name in names } && (e.node until ast.next(e.node)).any { ast.kind(it) == REFERENCE_EXPRESSION && ast.name(it) in names }) decline("assignment after a lambda")
                }
                if (once == 2) onceNodes.add(e.node)
                // What comes out of it can have the type of a variable that K2 does not settle there.
                if (infer.builders.isNotEmpty() && p.type.classType?.args.orEmpty().dropLast(1).any { projects(it.type) }) decline("projection of a type parameter in builder inference")
                postponed.add(Postponed(e, wanted, scope, holding(fn, slot, args, a), inlined && !p.crossinline, once > 0, a, p.type.classType?.args?.lastOrNull()?.type.let { it is ClassType && mentionsParam(it) { q -> q in fn.typeParams || q in fn.owner?.params.orEmpty() && fn.isConstructor } }))
            } else if (fn.origin == Origin.JAVA && (p.vararg == null || !arg.spreads(p)) && infer.check { infer.takes(wanted, e.type) }) later { checkWrites(infer.zonk(e.type), infer.zonk(wanted)) }
            else if (!infer.check { infer.takes(wanted, e.type) }) {
                val suspended = suspended(e, wanted, if (p.vararg != null && !arg.spreads(p)) p.vararg else p.type)
                if (suspended != null) {
                    arg.expr = SuspendWrap(e, suspended, frame.conversions++)
                    infer.zonk(wanted).classType!!.let { c -> if (c.symbol !is FunctionClass) {
                        if (p.vararg != null || admitsNull(e.type)) decline("functional interface vararg")
                        arg.expr = SamWrap(arg.expr, ClassType(c.symbol, c.args.map { Arg(Variance.INV, it.type) }, false))
                    } }
                    if (p.vararg == null) values[slot] = arg.expr
                    continue
                }
                val c = infer.zonk(wanted).classType ?: decline("type mismatch")
                values[slot] = SamWrap(e, ClassType(c.symbol, c.args.map { Arg(Variance.INV, it.type) }, false))
                if (p.vararg != null) decline("functional interface vararg")
                continue
            }
            if (p.vararg == null) values[slot] = e
        }
        for ((slot, items) in varargs) {
            val p = fn.params[slot]
            val element = a.subst(p.vararg!!)
            for (i in items) if (i.spreads(p) && i.expr !is Deferred) later { if (mayBeNull(infer.zonk(i.expr.type))) decline("spread of null") }
            values[slot] = ArrayOf(element, items.map { it.expr }, BooleanArray(items.size) { items[it].spreads(p) }, a.paramTypes[slot]).also { it.taken = p.vararg }
        }
        val inOrder = written.indices.all { it == 0 || written[it] > written[it - 1] }
        val order = if (inOrder) null else (a.contexts.indices + written).toIntArray()
        val result = if (fn.origin == Origin.JAVA && !fn.isConstructor && a.candidate.dispatch?.let { throughRaw(fn, it) } == true) rawMember(fn.result) else a.result
        if (fn.owner != null && fn.typeParams.isEmpty()) ofNothing(result)
        val e: Expr = when {
            fn.intrinsic == "sam" -> SamOrLambda(values[0]!!, result)
            fn.isConstructor -> New(fn, a.candidate.dispatch, values, result).also { it.order = order; it.paramTypes = a.paramTypes }
            else -> Call(called(fn, values), a.candidate.dispatch, if (extra == 1) null else a.candidate.receiver, values, result, a.typeArgs, a.candidate.viaSuper).also {
                it.order = order
                it.paramTypes = a.paramTypes
                it.receiverType = fn.receiver?.let { r -> a.subst(r) }
                it.owner = a.candidate.owner
            }
        }
        val open = infer.zonk(result).mentionsVar()
        if (dependent && open) advance(lambdas, a.result)
        if (!dependent || !open) {
            if (expected != null && open) {
                val m = infer.mark()
                if (!infer.sub(result, expected)) infer.rollback(m)
            }
            vague = branched && expected?.symbol === Builtins.any.symbol
            complete(vars, lambdas)
            vague = false
            settle(e)
        }
        foldLiterals(e)?.let { return it }
        applyContract(fn, e, args, a)
        return e
    }

    /** `suspend { }` is a call that has to look like a modifier. */
    private fun suspendModifier(fn: FunctionSymbol, n: Int, types: List<Type>?) {
        val plain = types == null && ast.kind(n) == CALL_EXPRESSION && !ast.has(n, VALUE_ARGUMENT_LIST) && ast.has(n, LAMBDA_ARGUMENT) && ast.name(ast.first(n)) == "suspend" &&
            ast.parent(n).let { p -> ast.kind(p) != DOT_QUALIFIED_EXPRESSION && ast.kind(p) != SAFE_ACCESS_EXPRESSION || ast.first(p) == n }
        if (!plain || fn.name != "suspend" || fn.pack != "kotlin" || fn.origin != Origin.KOTLIN) decline("suspend as a function name")
    }

    private fun inlineUpTo(owner: Frame): Boolean {
        var f: Frame? = frame
        while (f != null && f !== owner) {
            if (!f.inlined) return false
            f = f.parent
        }
        return true
    }

    /** A search in a collection must look for a type that one of its operands has. The marker of such functions is not in their class files. */
    private fun onlyInput(fn: FunctionSymbol, a: Applied, args: List<CallArg>) {
        // The class file of `Map` in Java takes any key, where Kotlin wants one of the map.
        if (fn.origin == Origin.JAVA && fn.name == "getOrDefault" && fn.params.size == 2) a.candidate.dispatch?.let { on ->
            val map = library.classOrNull("kotlin/collections/Map")
            for (t in memberTypes(infer.zonk(on.type))) infer.view(t, map ?: return)?.let { m ->
                val key = args[a.slots.indexOf(0)].expr
                val other = args[a.slots.indexOf(1)].expr
                if (other is Deferred || m.args[1].variance == Variance.INV && !infer.check { infer.takes(m.args[1].type, infer.zonk(other.type)) }) decline("other type for a missing value")
                if (key is Deferred || m.args[0].variance != Variance.INV || !infer.check { infer.takes(m.args[0].type, infer.zonk(key.type)) }) decline("search for a type that is not an operand's")
            }
        }
        if (fn.origin != Origin.KOTLIN || fn.name !in searches || fn.pack != "kotlin/collections" || a.vars.isEmpty()) return
        // K2 knows such a value by all bounds together, which is the type of no operand.
        if (a.candidate.receiver?.real.let { it is GetProp && it.prop.type.classType?.args.orEmpty().any { p -> p.variance == Variance.OUT && (p.type as? ParamType)?.param?.bounds.orEmpty().size > 1 } }) decline("search for a type that is not an operand's")
        for (v in a.vars) {
            // The value for a missing key can be anything.
            if (fn.name == "getOrDefault" && v.param !== fn.typeParams[0]) continue
            // What a lambda or a reference gives can still take part.
            val t = if (args.any { it.expr is Deferred } || (v.lowers + v.equals).any { infer.zonk(it).mentionsVar() }) null else infer.solve(v)
            if (t == null) later { found(v, infer.zonk(VarType(v, false))) } else found(v, t)
        }
    }

    private fun found(v: InferVar, t: Type) {
        fun same(i: Type): Boolean = if (i is LitType) i.default() == t else infer.check { infer.equal(i, t) } || infer.check { infer.sub(i, t) && infer.sub(t, i) }
        if ((v.lowers + v.equals + v.uppers).none { u -> same(infer.approximate(infer.zonk(u), true)) }) decline("search for a type that is not an operand's")
    }

    /** Arguments of reified parameters must be known at run time. */
    private fun reified(fn: FunctionSymbol, a: Applied) {
        if (a.candidate.alias != null) {
            if (fn.owner?.id == "kotlin/Array") later { known(infer.zonk(a.paramTypes[1]).classType!!.args.last().type.let { val z = infer.zonk(it); if (z is FlexType) z.lower else z }) }
            return
        }
        val params = if (fn.isConstructor) (if (fn.owner!!.id == "kotlin/Array") fn.owner!!.params else return) else fn.typeParams
        for ((i, p) in params.withIndex()) {
            if (!p.reified && !fn.isConstructor) continue
            val t = a.typeArgs[i]
            // Beside a null in another branch, K2 takes it for Nothing and rejects that.
            if (t is VarType && t.v.fixed == null && t.v.lowers.isEmpty() && t.v.equals.isEmpty()) later { if (t.v.uppers.drop(t.v.bounds).any { u -> u is VarType && u.v.lowers.any { it == Builtins.nothingOrNull } }) decline("reified type from a branch") }
            later {
                val z = infer.zonk(t).let { if (it is FlexType) it.lower else it }
                if (t is ParamType && t.definite) decline("type argument that cannot be null")
                if (!(z.nullable && z.isClass("kotlin/Nothing") && fn.isTypeOf)) known(z)
            }
        }
    }

    private fun known(t: Type) {
        if (t is ParamType && !t.param.reified || t is InterType || t is CapturedType || t is ClassType && t.symbol === Builtins.nothing.symbol) decline("type argument is not reified")
        if (t is ClassType && t.symbol.id == "kotlin/Array") for (a in t.args) if (a.variance == Variance.INV) known(infer.zonk(a.type).let { if (it is FlexType) it.lower else it })
    }

    /** The function to call: the one that declares the defaults, when the call leaves out parameters of an override. */
    private fun called(fn: FunctionSymbol, values: Array<Expr?>): FunctionSymbol {
        expand(fn)
        val missing = values.indices.filter { values[it] == null && fn.params[it].vararg == null && !fn.params[it].default }
        if (missing.isEmpty()) return fn
        val sources = missing.map { fn.defaultSource(it)!!.symbol }.distinct()
        val source = sources.singleOrNull() ?: decline("defaults of several functions")
        if (values.indices.any { values[it] == null && !source.params[it].default }) decline("defaults of several functions")
        return source
    }

    private fun foldLiterals(e: Expr): Expr? {
        if (e !is Call || e.fn.owner?.id.let { it != "kotlin/Int" && !(it == "kotlin/Long" && e.fn.name == "unaryMinus") } || e.dispatch !is Const || (e.dispatch.type !is LitType) || (e.dispatch.type as LitType).unsigned) return null
        val a = (e.dispatch.type as LitType).value
        val arg = e.args.firstOrNull()
        if (e.args.size > 1 || arg != null && !(arg is Const && arg.type is LitType)) return null
        val b = (arg?.type as? LitType)?.value
        val r = when (e.fn.name) {
            "unaryMinus" -> -a
            "unaryPlus" -> a
            "plus" -> a + b!!
            "minus" -> a - b!!
            "times" -> a * b!!
            "div" -> if (b == 0L) return null else a / b!!
            "rem" -> if (b == 0L) return null else a % b!!
            else -> return null
        }
        // Int arithmetic wraps where Long arithmetic does not. Only agree with both.
        if (a in Int.MIN_VALUE..Int.MAX_VALUE && (b == null || b in Int.MIN_VALUE..Int.MAX_VALUE) && r !in Int.MIN_VALUE..Int.MAX_VALUE) decline("literal overflow")
        return Const(r, LitType(r, false, b != null || (e.dispatch.type as LitType).computed))
    }

    /** 0 when a lambda can run at any time, 1 when it runs in place, 2 when it runs exactly once. */
    override fun inPlace(fn: FunctionSymbol, slot: Int): Int {
        val contract = fn.contract ?: return 0
        for (effect in contract.effects) if (effect is CallsInPlace && effect.param - 1 == slot) return if (effect.kind == ProtoBuf.Effect.InvocationKind.EXACTLY_ONCE) 2 else 1
        return 0
    }

    private fun applyContract(fn: FunctionSymbol, e: Expr, args: List<CallArg>, a: Applied) {
        val contract = fn.contract ?: return
        applyContract(contract, e, assigned(args), a.subst) { argument(it, args, a) }
    }

    /** K2 loses the contract of a generic class in some of its subclasses. */
    private fun inherited(owner: ClassSymbol, dispatch: Expr?) {
        if (dispatch != null && owner.params.isNotEmpty() && memberTypesOf(dispatch.type).none { it.symbol === owner }) decline("contract from a generic superclass")
    }

    /** The function sees the value from before a later argument assigns the variable. */
    private fun assigned(args: List<CallArg>): Set<String> = args.flatMapTo(HashSet()) { assignedNames(ast, it.node) }

    /** The value for a parameter of a contract. */
    private fun argument(param: Int, args: List<CallArg>, a: Applied): Expr? = when {
        param == 0 -> a.candidate.receiver ?: a.candidate.dispatch
        param <= a.contexts.size -> a.contexts[param - 1]
        else -> args.indices.firstOrNull { a.slots[it] == param - 1 }?.let { args[it].expr }
    }

    /** What is known in the lambda for a parameter. */
    private fun holding(fn: FunctionSymbol, slot: Int, args: List<CallArg>, a: Applied): Flow {
        var out = flow
        for (effect in fn.contract?.effects ?: return out) if (effect is HoldsIn && effect.param - 1 == slot) out = conclude(effect.condition, false, out, a.subst) { argument(it, args, a) }.forgetNames(assigned(args))
        return out
    }

    /** Learns from a contract what follows from the call or read [e], [operand] gives the values for the parameters. */
    private fun applyContract(contract: Contract, e: Expr, changed: Set<String>, subst: Subst, operand: (Int) -> Expr?) {
        val effects = contract.effects.filterIsInstance<Returns>()
        if (effects.isEmpty()) return
        if (e is Call) e.fn.owner?.let { inherited(it, e.dispatch) } else if (e is GetProp) e.prop.owner?.let { inherited(it, e.dispatch) }
        for (effect in effects) if (effect.value == Returned.ANY) conclude(effect.condition, false, flow, subst, operand).let { flow = it.forgetNames(changed) }
        for (effect in effects) when (effect.value) {
            Returned.TRUE -> { e.yes = conclude(effect.condition, false, e.yes ?: flow, subst, operand).forgetNames(changed); if (e.no == null) e.no = flow }
            Returned.FALSE -> { e.no = conclude(effect.condition, false, e.no ?: flow, subst, operand).forgetNames(changed); if (e.yes == null) e.yes = flow }
            Returned.NOT_NULL -> conclude(effect.condition, false, flow, subst, operand).let { e.present = e.present + it.forgetNames(changed).since(flow) }
            else -> Unit
        }
    }

    /** What is known at [base] and that [c] holds, or does not when it is [inverted]. */
    private fun conclude(c: Condition, inverted: Boolean, base: Flow, subst: Subst, operand: (Int) -> Expr?): Flow = when (c) {
        is Opposite -> conclude(c.condition, !inverted, base, subst, operand)
        is Combined -> {
            val left = conclude(c.left, inverted, base, subst, operand)
            if (c.and != inverted) conclude(c.right, inverted, left, subst, operand) else left.join(conclude(c.right, inverted, base, subst, operand))
        }
        is IsNull -> operand(c.param)?.takeIf { c.negated != inverted }?.let { nonNull(it, base) } ?: base
        is IsTrue -> {
            var out = base
            operand(c.param)?.let { if (inverted) it.no else it.yes }?.let { f -> for ((k, types) in f.facts) for (t in types) out = out.learn(k, t) }
            out
        }
        is IsType -> {
            val value = operand(c.param)
            val type = infer.zonk(subst(c.type))
            val holds = c.negated == inverted
            if (type.mentionsVar()) {
                if (value == null) return base
                // The type of what has no name is of no use to the code after it.
                if (holds && key(value) == null) return if (admitsNull(c.type)) base else nonNull(value, base)
                decline("type in a contract that is not known yet")
            }
            when {
                value == null -> base
                holds -> (if (type.isClass("kotlin/Any")) base else base.learn(key(value), type)).let { if (admitsNull(c.type)) it else nonNull(value, it) }
                admitsNull(type) -> nonNull(value, base)
                else -> base
            }
        }
    }

    // ---- operators ----

    /** Operator candidates. A receiver that can be null only has extensions. */
    private fun operators(name: String, receiver: Expr): Levels = if (standsBehind(receiver)) decline("operator on a value behind a class of its name") else levels(name, receiver).let { all -> Levels { take -> all.each { level -> give(level.filter { it.fn.isOperator && !it.invoke }, take) } } }

    /** The caller passes the marks it took before it resolved arguments that depend on the operator. */
    private fun tryOperator(name: String, receiver: Expr, args: List<Expr>, vars: Int = open.size, lambdas: Int = postponed.size, expected: Type? = null): Expr? {
        // The assigned value is the last parameter, even when `set` has defaults before it.
        val list = args.mapIndexed { i, it -> CallArg(null, false, it, name == "set" && i == args.lastIndex) }
        val applied = choose(operators(name, receiver), list, null, null) ?: return null
        if (name == "set" && args.last() is Deferred && interfaceOf(applied.paramTypes.last()) != null) decline("type mismatch")
        return finish(applied, list, expected, false, minOf(vars, open.size), minOf(lambdas, postponed.size), null)
    }

    private fun binary(n: Int, expected: Type?, dependent: Boolean): Expr {
        val op = ast.child(n, OPERATION_REFERENCE)
        val token = ast.first(op)
        val kind = ast.kind(token)
        val left = ast.first(n)
        val right = ast.last(n)
        when (kind) {
            ANDAND, OROR -> {
                val a = convertOrDecline(full(left, Builtins.boolean), Builtins.boolean)
                val before = flow
                flow = (if (kind == ANDAND) a.yes else a.no) ?: flow
                // Nothing runs after `false &&`, and nothing is learned there.
                val skipped = literal(left, kind == OROR)
                if (skipped) flow = before.end()
                val b = convertOrDecline(full(right, Builtins.boolean), Builtins.boolean)
                val e = Logic(kind == ANDAND, a, b)
                val after = flow
                if (b.type == Builtins.nothing) {
                    // K2 still takes both answers for possible.
                    if (skipped) { e.yes = before; e.no = before; flow = before; return e }
                    // What the first operand tells is lost with the jump.
                    val gone = before.withAssignments(after).end()
                    if (kind == ANDAND) { e.yes = gone; e.no = (a.no ?: before).join(gone) } else { e.no = gone; e.yes = (a.yes ?: before).join(gone) }
                    // Only one answer of the first operand leads past the jump.
                    flow = (if (kind == ANDAND) a.no else a.yes) ?: before
                    return e
                } else if (skipped) {
                    // K2 still takes both answers for possible.
                    if (kind == ANDAND) { e.yes = before; e.no = a.no ?: before } else { e.no = before; e.yes = a.yes ?: before }
                    flow = before
                    return e
                } else if (kind == ANDAND) { e.yes = b.yes ?: after; e.no = (a.no ?: before).join(b.no ?: after) }
                else { e.no = b.no ?: after; e.yes = (a.yes ?: before).join(b.yes ?: after) }
                flow = before.join(after)
                if (b.type != Builtins.nothing) assignedAlike(e, flow)
                return e
            }
            ELVIS -> return elvis(left, right, expected, dependent)
            EQEQ, EXCLEQ, EQEQEQ, EXCLEQEQEQ -> {
                val a = full(left, null)
                val b = full(right, null)
                return equality(a, b, kind == EQEQEQ || kind == EXCLEQEQEQ, kind == EXCLEQ || kind == EXCLEQEQEQ, right)
            }
            KW_IN, NOT_IN -> {
                val container = full(right, null)
                val vars = open.size
                val lambdas = postponed.size
                return contains(container, argument(left), kind == NOT_IN, vars, lambdas)
            }
            LT, GT, LTEQ, GTEQ -> {
                val a = full(left, null)
                if (standsBehind(a)) decline("operator on a value behind a class of its name")
                val vars = open.size
                val lambdas = postponed.size
                val b = argument(right)
                val x = a.type.let { if (it is LitType) it.default() else it }
                val y = infer.zonk(b.type)
                if (x is ClassType && x.symbol.id in primitives && !x.nullable && (y == x || y is LitType && !y.nullable && y.fits(x))) return Compare(kind, a, b).also { a.type = x; b.type = x }
                val call = tryOperator("compareTo", a, listOf(b), vars, lambdas) ?: decline("missing compareTo")
                if (call.type != Builtins.int) decline("compareTo result")
                return Compare(kind, call, Const(0, Builtins.int), byCall = true)
            }
            in assignments -> decline("assignment as a value")
        }
        val vars = open.size
        val lambdas = postponed.size
        val a = receiver(settle((if (branches(left)) full(left, null) else resolve(left, null, false)).let { if (it is Qualifier) instance(it) else if (it is Deferred) full(left, null) else it }))
        val arg = CallArg(null, false, argument(right))
        val levels = if (kind == IDENTIFIER) levels(ast.name(token), a).let { all -> Levels { take -> all.each { l -> give(l.filter { it.fn.isInfix }.onEach { if (it.invoke) decline("infix invoke of a value") }, take) } } } else operators(binaryNames[kind] ?: decline("operator ${kindNames[kind]}"), a)
        val applied = choose(levels, listOf(arg), null, expected) ?: decline("missing operator")
        return finish(applied, listOf(arg), expected, dependent, vars, lambdas, null)
    }

    /** The answer of a condition tells nothing about what its second part, which does not always run, has assigned. */
    private fun assignedAlike(e: Expr, after: Flow) {
        if (e.yes!!.assigned != after.assigned || e.yes!!.touched != after.touched) e.yes = e.yes!!.withAssignments(after)
        if (e.no!!.assigned != after.assigned || e.no!!.touched != after.touched) e.no = e.no!!.withAssignments(after)
    }

    /** `x in y` is `y.contains(x)` and evaluates y first. */
    private fun contains(container: Expr, item: Expr, negated: Boolean, vars: Int = open.size, lambdas: Int = postponed.size): Expr {
        // The one that Java declares looks for a value.
        if (memberTypesOf(container.type).any { t -> t.symbol.ancestry.keys.any { it.id == "java/util/concurrent/ConcurrentHashMap" } }) decline("contains of a concurrent map")
        val e = tryOperator("contains", container, listOf(item), vars, lambdas) ?: decline("missing contains")
        convertOrDecline(e, Builtins.boolean)
        (e.real as? Call)?.written = true
        return if (negated) Not(e) else e
    }

    private fun nonNull(e: Expr, f: Flow): Flow {
        var out = f
        key(e, read = false)?.let { out = out.learn(it, Builtins.any) }
        if (e is GetLocal && stable(e.local, read = false)) out = out.learn(e.local, Builtins.any)
        out = out.learn(e.present)
        if (e is Cast && e.safe) key(e.value, read = false)?.let { out = out.learn(it, e.target) }
        if (e is Cast) out = nonNull(e.value, out)
        return out
    }

    /** Compares [a] with [b], which the code at [right] computes. */
    private fun equality(a: Expr, b: Expr, identity: Boolean, negated: Boolean, right: Int): Expr {
        val x = infer.zonk(a.type)
        val y = infer.zonk(b.type)
        // A literal has a type of its own here, so that `long == 1` compares numbers of different types.
        if (x is LitType) a.type = x.default()
        if (y is LitType) b.type = y.default()
        if (x is LitType && y is LitType && a.type != b.type) decline("comparison of literals")
        val p = a.type
        val q = b.type
        if (!admitsNull(p) || !admitsNull(q) || isNull(a) == isNull(b)) if (!isNull(a) && !isNull(b)) {
            if (building(p) || building(q)) later { checkComparable(infer.zonk(p), infer.zonk(q), identity) }
            else checkComparable(if (p == Builtins.nothingOrNull) selectableType(a) else p, if (q == Builtins.nothingOrNull) selectableType(b) else q, identity)
        }
        if (identity && (building(p) || building(q))) decline("identity in builder inference")
        if (identity && (primitive(p) || primitive(q)) && !(isNull(a) || isNull(b)) && !(p == q && p.symbol!!.id in whole)) decline("identity of a primitive")
        if (identity && !isNull(a) && !isNull(b) && (memberTypesOf(p) + memberTypesOf(q)).any { it.symbol.value }) decline("identity of a value class")
        val e = nullSafeEquality(a, b, negated)?.takeIf { !identity } ?: Equals(a, b, identity, negated)
        var same = flow
        var different = flow
        fun none(e: Expr, f: Flow): Flow = ((infer.zonk(e.type) as? FlexType)?.upper?.takeIf { admitsNull(it) }?.let { f.learn(key(e, read = false), it) } ?: f).learn(key(e, read = false), if (admitsNull(e.type)) Builtins.nothingOrNull else Builtins.nothing)
        if (isNull(b)) { different = nonNull(a, different); same = none(a, same) } else if (isNull(a)) { different = nonNull(b, different); same = none(b, same) }
        else {
            if (!admitsNull(q)) same = nonNull(a, same)
            if (!admitsNull(p)) same = nonNull(b, same)
            // A literal or a value that can be null says nothing about the class of the other one.
            if ((identity || overridesNoEquals(p)) && b !is Const && !admitsNull(q)) key(a, read = false)?.let { same = same.learn(it, q) }
        }
        // `x?.isEmpty() == true` also says that x is not null.
        if (b is Const && b.value is Boolean) same = same.learn(a.present)
        if (b is Const && b.value is Boolean && a.type == Builtins.boolean) {
            val (t, f) = if (b.value) a.yes to a.no else a.no to a.yes
            same = t ?: same
            different = f ?: different
        }
        val changed = assignedNames(ast, right)
        if (changed.isNotEmpty()) { same = same.forgetNames(changed); different = different.forgetNames(changed) }
        e.yes = if (negated) different else same
        e.no = if (negated) same else different
        return e
    }

    /** `a?.b == c` on primitives is false without a look at `c` when `a` is null. */
    private fun nullSafeEquality(a: Expr, b: Expr, negated: Boolean): Expr? {
        val call = (a as? Block)?.safeCall ?: return null
        if (isNull(b)) {
            // The type can deny the null that the test finds.
            call.type = call.type.with(true)
            a.type = a.type.with(true)
            return null
        }
        if (!primitive(call.then.type) || call.then.type.nullable || !primitive(b.type) || b.type.nullable) return null
        val inner = If(call.condition, Equals(call.then, b, false, negated), Const(negated, Builtins.boolean), Builtins.boolean)
        return Block(a.body.dropLast(1) + inner, Builtins.boolean)
    }

    private fun overridesNoEquals(t: Type): Boolean = memberTypesOf(t).any { it.symbol.kind == ClassKind.ENUM }
    private fun isNull(e: Expr) = e is Const && e.value == null
    private fun primitive(t: Type) = t is ClassType && t.symbol.id in primitives

    /** K2 rejects a comparison whose operands can never be equal. */
    private fun checkComparable(p: Type, q: Type, identity: Boolean) {
        val a = memberTypesOf(p)
        val b = memberTypesOf(q)
        // An `equals` of other classes can say what it likes.
        if (!identity && (a + b).none { it.symbol.let { c -> c.value || c.id in primitives || c.id == "kotlin/String" || c.kind == ClassKind.ENUM || c.kind == ClassKind.ENUM_ENTRY } }) return
        for (x in a) for (y in b) {
            val s = x.symbol
            val t = y.symbol
            if (s === t || s === Builtins.nothing.symbol || t === Builtins.nothing.symbol) continue
            if (disjoint(s, t)) decline("incompatible comparison")
        }
    }

    private fun elvis(left: Int, right: Int, expected: Type?, dependent: Boolean): Expr {
        val out = ArrayList<Expr>()
        val cast = casting
        val wanted = expected?.with(true)
        if (expected != null && expected === cast) casting = wanted
        val lambdas = postponed.size
        val built = builds
        decided = false
        val literally = infer.literally
        val a = full(left, wanted, part = true)
        val number = (decided || infer.literally != literally) && infer.zonk(a.type).let { it.mentionsVar() || Builtins.int.symbol in numbers(it) || Builtins.uint.symbol in numbers(it) }
        casting = cast
        val before = flow
        val l = Local("\$elvis", inferredType(a), false)
        l.kept = a
        // The right side can tell what a call on the left gives, if nothing else does.
        if (unknown(a, lambdas)) later { l.type = inferredType(a) }
        l.owner = frame
        l.alias = key(a)
        out.add(SetLocal(l, a, declares = true))
        // A lambda is what the left side would have been.
        val like = if (expected == null && givesLambda(right)) (infer.zonk(a.type) as? ClassType)?.takeIf { it.symbol is FunctionClass && !it.mentionsVar() }?.with(false) else null
        val b = if (like != null) full(right, like) else value(right, expected, dependent)
        // K2 gives the left side the type of the right one before it looks into the lambda.
        if ((builds > built || (a.real as? Call)?.let { builds(it.fn) } == true) && (if (expected == null) frame.isLambda else expected.mentionsVar())) decline("builder beside another value")
        // `42 ?: 1L` is a Long.
        (infer.zonk(a.type) as? LitType)?.let { t -> if (infer.zonk(b.type).let { if (it is LitType) it.unsigned != t.unsigned else it != t.default() && it != Builtins.nothing }) decline("literal before `?:`") }
        // K2 weighs a number that a call on the left has from a literal against the right side in the same way.
        if (number) infer.zonk(b.type).let { u -> if (u.mentionsVar() || !numbers(infer.zonk(a.type)).containsAll(numbers(if (u is LitType) u.default() else u))) decline("literal before `?:`") }
        val present = nonNull(a, before)
        // K2 learns nothing about `a` from `a?.b ?: return` if `b` never exists.
        if (flow.dead && ast.kind(left) == SAFE_ACCESS_EXPRESSION && infer.zonk(a.type).isClass("kotlin/Nothing") && a.real !is Const) decline("safe access that never gives a value")
        flow = if (flow.dead) present else before.join(flow)
        val kept = definite(refine(l.alias, l.type)).let { if (number && dependent) guess(it) else it }
        val first = GetLocal(l, kept)
        val type = joined(listOf(first, b), expected, elvis = true)
        val value: Expr = If(Equals(GetLocal(l, l.type), Const(null, Builtins.nothingOrNull), true, true), first, b, type)
        out.add(value)
        return Block(out, type).also { e ->
            e.elvis = b.type != Builtins.nothing
            // `a?.b() ?: false` is only true if `a` is there.
            val other = (b.real as? Const)?.value as? Boolean ?: return@also
            if (flow.dead || present.dead) return@also
            val told = flow.learn(present.since(flow))
            if (other) e.no = told else e.yes = told
        }
    }

    private fun prefix(n: Int, expected: Type?): Expr {
        val op = ast.kind(ast.first(ast.child(n, OPERATION_REFERENCE)))
        val operand = ast.last(n)
        when (op) {
            PLUSPLUS, MINUSMINUS -> {
                val out = ArrayList<Expr>()
                if (ast.kind(operand) == SAFE_ACCESS_EXPRESSION) decline("prefix step on a safe call")
                if (safeBase(operand) >= 0) return underSafe(safeBase(operand)) { prefix(n, null) }
                val place = stepPlace(operand, out)
                checkStep(place.read())
                val new = settle(step(op, place.read()) ?: decline("missing operator"))
                out.add(place.write(new))
                val result = place.read()
                out.add(result)
                return Block(out, result.type)
            }
            EXCL -> {
                val e = full(operand, Builtins.boolean)
                if (standsBehind(e)) decline("operator on a value behind a class of its name")
                if (e.type == Builtins.boolean) return Not(e).also { it.yes = e.no; it.no = e.yes }
                return tryOperator("not", e, emptyList()) ?: decline("missing operator")
            }
            MINUS, PLUS -> {
                if (op == MINUS && ast.kind(operand) == INTEGER_CONSTANT && ast.raw(operand).replace("_", "").let { it == "9223372036854775808" || it == "9223372036854775808L" }) decline("literal out of range")
                val e = full(operand, expected)
                return tryOperator(if (op == MINUS) "unaryMinus" else "unaryPlus", e, emptyList()) ?: decline("missing operator")
            }
            else -> decline("prefix operator")
        }
    }

    private fun step(op: Int, value: Expr): Expr? = tryOperator(if (op == PLUSPLUS) "inc" else "dec", value, emptyList())

    /** A variable that is null and then found not to be has the type `Nothing`, whose `inc` is ambiguous to K2. */
    private fun checkStep(old: Expr) {
        if (!admitsNull(infer.zonk(old.type)) && Nulled(key(old) ?: return) in flow.facts) decline("step of an impossible value")
    }

    private fun stepPlace(n: Int, out: MutableList<Expr>): Place {
        var target = n
        while (ast.kind(target) == PARENTHESIZED) target = ast.last(target)
        if (ast.kind(target) != ARRAY_ACCESS_EXPRESSION) return place(target, out).also { if (!it.writable) decline("value reassigned") }
        val base = temp(full(ast.first(target), null), out)
        val indices = indices(target).map { temp(full(it, null).also { e -> (e.type as? LitType)?.let { lit -> e.type = lit.default() } }, out) }
        fun read() = settle(tryOperator("get", base, indices) ?: decline("missing get"))
        return object : Place(read().type, true) {
            override fun read(): Expr = settle(tryOperator("get", base, indices)!!)
            override fun write(value: Expr) = tryOperator("set", base, indices + value) ?: decline("missing set")
        }
    }

    private fun postfix(n: Int, expected: Type?, dependent: Boolean): Expr {
        val op = ast.kind(ast.first(ast.child(n, OPERATION_REFERENCE)))
        val operand = ast.first(n)
        if (op == EXCLEXCL) {
            val literally = infer.literally
            val e = selectable(full(operand, expected?.with(true), part = dependent, number = dependent))
            val guessed = dependent && infer.literally != literally
            if (needless(e)) decline("needless null check of a type parameter")
            flow = nonNull(e, flow)
            // `null!!` has the type that its place expects, and the code behind it can be reached if that is not Nothing.
            return NotNull(e, if (expected != null && !expected.mentionsVar() && (isNull(e) || infer.zonk(e.type) == Builtins.nothingOrNull)) expected else definite(e.type).let { if (guessed) guess(it) else it })
        }
        if (op != PLUSPLUS && op != MINUSMINUS) decline("postfix operator")
        if (safeBase(operand) >= 0) return underSafe(safeBase(operand)) { postfix(n, null, false) }
        if (ast.kind(operand) == SAFE_ACCESS_EXPRESSION) return safely(operand) { place, out -> postfix(op, place, out) }
        val out = ArrayList<Expr>()
        return postfix(op, stepPlace(operand, out), out)
    }

    /** Steps the place after the preparation in [out]. The value is the one from before. */
    private fun postfix(op: Int, place: Place, out: MutableList<Expr>): Expr {
        val old = place.read()
        checkStep(old)
        val l = Local("\$old", inferredType(old), false)
        l.owner = frame
        out.add(SetLocal(l, old, declares = true))
        val new = settle(step(op, GetLocal(l, l.type)) ?: decline("missing operator"))
        out.add(place.write(new))
        out.add(GetLocal(l, l.type))
        return Block(out, l.type)
    }

    // ---- lambdas and references ----

    override fun lambda(n: Int, inputs: List<Type>?, receiver: Boolean, contexts: Int, result: Type?, inlined: Boolean, inPlace: Boolean, kind: LambdaKind?): LambdaExpr {
        val marked = ast.parent(n).let { ast.kind(it) == ANNOTATED_EXPRESSION && file.bodies.isComposableLambda(file, it, scope) }
        val kind = kind ?: if (marked) LambdaKind.COMPOSABLE else LambdaKind.PLAIN
        if (marked && kind != LambdaKind.COMPOSABLE) decline("composable lambda for another function type")
        if (ast.kind(n) == FUNCTION) decline("anonymous function argument")
        val literal = ast.child(n, FUNCTION_LITERAL)
        val f = Frame(frame, frame.owner, frame.name)
        f.isLambda = true
        f.inlined = inlined
        f.suspends = kind == LambdaKind.SUSPEND
        f.composable = kind == LambdaKind.COMPOSABLE
        f.exactlyOnce = postponedOnce(n)
        val outer = ast.parent(n)
        // `suspend { }` looks like a modifier, so K2 gives it no label.
        f.label = if (ast.kind(outer) == LABELED_EXPRESSION) label(outer) else calleeName(n).takeIf { it != "suspend" }
        f.beforeSuper = frame.beforeSuper
        f.result = result
        val explicit = ast.children(ast.child(literal, VALUE_PARAMETER_LIST), VALUE_PARAMETER)
        val types = ArrayList<Type>()
        val setup = ArrayList<Expr>()
        val before = flow
        val apart = !inPlace && !inlined
        if (apart) f.closure = n
        val changed = if (apart) emptySet() else assignedNames(ast, literal)
        flow = if (apart) inClosure(n) else flow.forgetNames(changed)
        val body: Expr = nested(f) {
            var inner: Scope = scope
            val given = inputs?.toMutableList() ?: ArrayList()
            val params = ArrayList<Local>()
            f.contexts = contexts
            repeat(contexts) { i ->
                val t = given.removeAt(0)
                params.add(Local("\$context\$$i", t, false).also { it.owner = f })
                types.add(t)
            }
            val implicit = params.toList()
            if (receiver && (contexts > 0 || explicit.size != given.size)) {
                val t = given.removeAt(0)
                val self = Local("\$this\$${f.label ?: "lambda"}", t, false)
                self.owner = f
                f.receiver = self
                types.add(t)
                inner = ReceiverScope(self, f.label, inner)
            }
            if (implicit.isNotEmpty()) { inner = ContextScope(implicit, inner); contextual = true }
            within(LocalScope(inner)) {
                if (explicit.isEmpty()) {
                    if (given.size == 1 && ast.child(literal, VALUE_PARAMETER_LIST) < 0 && ast.child(literal, ARROW) < 0) {
                        params.add(Local("it", given[0], false).also { it.owner = f; locals().variables["it"] = it })
                        types.add(given[0])
                    } else if (given.isNotEmpty()) decline("lambda parameters")
                } else for ((i, p) in explicit.withIndex()) {
                    val typeNode = ast.child(p, TYPE_REFERENCE)
                    val declared = if (typeNode >= 0) written(typeNode) else given.getOrNull(i) ?: decline("lambda parameter without a type")
                    types.add(declared)
                    if (ast.has(p, MODIFIER_LIST)) decline("lambda parameter modifier")
                    val names = ast.child(p, DESTRUCTURING_DECLARATION)
                    if (names >= 0) {
                        if (limits().limited) signature(listOf(declared))
                        val holder = Local("\$destruct", declared, false)
                        holder.owner = f
                        params.add(holder)
                        components(names, holder, false, setup)
                    } else Local(ast.name(p), declared, false).also { l ->
                        l.owner = f
                        l.node = p
                        if (l.name != "_" && locals().variables.put(l.name, l) != null) decline("redeclaration")
                        params.add(l)
                    }
                }
                f.params = params
                // Its variables can have the names of the parameters.
                within(LocalScope(scope)) { lambdaBody(ast.child(literal, BLOCK), f, result) }
            }
        }
        open.addAll(f.held)
        flow = flow.join(f.exit)
        // Here the function around the lambda, which it is there to choose, decides.
        val yields = result == null && f.returned.size == 1 && infer.builders.isEmpty() && infer.zonk(f.returned[0]).mentionsVar()
        if (yields) f.result = f.returned[0]
        else if (result == null) f.returned.filter { infer.zonk(it).mentionsVar() }.let { open ->
            // What one result leaves open follows from the others.
            if (open.isNotEmpty()) {
                f.returned.removeAll(open)
                if (f.returned.all { infer.zonk(it).isClass("kotlin/Nothing") }) decline("not enough information to infer a type")
                val known = infer.approximate(infer.joinValues(f.returned.map { t -> infer.approximate(infer.zonk(t), true) }), true)
                if (known is LitType || open.any { !infer.sub(it, known) }) decline("type mismatch")
            }
        }
        if (result == null && !yields) f.result = infer.approximate(infer.joinValues(f.returned.map { infer.approximate(infer.zonk(it), true) }), true).let { if (it is LitType) it.default() else it }
        // One `return` without a value makes the lambda return Unit, and then no other can have one.
        if (f.bare && (f.explicit.any { infer.zonk(it) != Builtins.unit } || infer.zonk(f.result!!).let { it !is VarType && it != Builtins.unit })) decline("lambda returns a value or none")
        f.body = if (setup.isEmpty()) body else Block(setup + body, body.type)
        if (inPlace && f.exactlyOnce) if (flow.dead && !before.dead) leave(n) else passed.add(n)
        flow = if (inPlace) (if (f.exactlyOnce) flow else before.withAssignments(Flow(before.facts, before.assigned, before.touched + flow.touched, implied = before.implied))).let { if (f.exactlyOnce && it.dead) Flow(before.facts, before.assigned, before.touched, before.dead, before.written + it.written) else it } else before
        val arity = types.size
        val symbol = library.classOrNull(kind.family + arity) ?: decline("large function type")
        val type = ClassType(symbol, types.map { Arg(Variance.INV, it) } + Arg(Variance.INV, f.result!!), false, f.receiver != null, contexts = contexts)
        f.end = ast.line(ast.end(n) - 1)
        return LambdaExpr(f, type).also { it.line = ast.line(ast.start(n)); if (!stating) it.name = file.localNames.of(n) }
    }

    override fun runsOnce(node: Int) { onceNodes.add(node) }
    private fun postponedOnce(n: Int): Boolean = onceNodes.contains(n)
    private val onceNodes = HashSet<Int>()

    private fun calleeName(n: Int): String? {
        var at = ast.parent(n)
        while (at >= 0 && ast.kind(at) in handed) at = ast.parent(at)
        return when (ast.kind(at)) {
            CALL_EXPRESSION -> ast.first(at).let { if (ast.kind(it) == REFERENCE_EXPRESSION) ast.name(it) else null }
            BINARY_EXPRESSION -> ast.name(ast.child(at, OPERATION_REFERENCE)).ifEmpty { null }
            else -> null
        }
    }

    /** Each `if` and `when` that ends a lambda, also inside another one. None has to have a value, and one without is `Unit`. */
    private val tails = HashSet<Int>()

    /** Whether a chain of `if` and `else if` has no last `else`. */
    private fun lacksElse(n: Int): Boolean = !ast.has(n, KW_ELSE) || ast.child(n, ELSE).let { it >= 0 && ast.kind(ast.first(it)) == IF && lacksElse(ast.first(it)) }

    private fun ends(n: Int) {
        when (ast.kind(n)) {
            BLOCK -> if (ast.last(n) >= 0) ends(ast.last(n))
            IF -> { tails.add(n); for (b in listOf(THEN, ELSE)) ast.child(n, b).let { if (it >= 0 && ast.first(it) >= 0) ends(ast.first(it)) } }
            WHEN -> { tails.add(n); for (entry in ast.children(n, WHEN_ENTRY)) ends(ast.last(entry)) }
            TRY -> { ends(ast.child(n, BLOCK)); for (c in ast.children(n, CATCH)) ends(ast.child(c, BLOCK)) }
        }
    }

    /** The value of a lambda is its last expression. When Unit is wanted the last expression is a statement. */
    private fun lambdaBody(block: Int, f: Frame, result: Type?): Expr {
        fun unit(t: Type) = t is FlexType && t.lower == Builtins.unit
        val asked = result?.let { infer.zonk(it) }
        // What becomes Unit in the end takes no value from the last statement either.
        val ends = asked is VarType && !asked.nullable && (asked.v.equals + asked.v.uppers).any { infer.zonk(it).let { t -> t == Builtins.unit || unit(t) } }
        if (ends && !infer.sub(Builtins.unit, asked)) decline("type mismatch")
        val wanted = if (ends || asked != null && unit(asked)) Builtins.unit else asked
        val loose = wanted is VarType && wanted.v.let { it.equals + it.lowers + it.uppers }.any { infer.zonk(it).let { t -> unit(t) || t.isClass("kotlin/Unit") && t.nullable } }
        if (block < 0 || ast.first(block) < 0) {
            if (wanted != null && !infer.sub(Builtins.unit, wanted)) decline("type mismatch")
            f.returned.add(Builtins.unit)
            return Block(emptyList(), Builtins.unit)
        }
        val last = ast.last(block)
        val asValue = wanted != Builtins.unit && isExpression(last) && !(ast.kind(last) == IF && !ast.has(last, KW_ELSE))
        if (asValue) ends(last)
        val e = statements(block, wanted, asValue, dependent = if (wanted == null) f.explicit.isNotEmpty() else wanted.mentionsVar())
        if (!asValue) {
            if (wanted == Builtins.unit) unbuilt(e, last)
            // K2 still wants to know what such a function returns.
            if (ends && ((e as? Block)?.body?.lastOrNull() ?: e).let { if (it is Discard) it.value else it }.let { it is Deferred || infer.zonk(it.type).classType?.symbol is FunctionClass }) decline("function for the Unit of a lambda")
            if (flow.dead) {
                // A lambda that ends in a loop without an end is for Unit, but one behind code that jumps can be for nothing.
                if (wanted != Builtins.unit) {
                    if (ast.kind(last) != WHILE && ast.kind(last) != DO_WHILE || f.returned.isNotEmpty() || wanted != null && !infer.sub(Builtins.unit, wanted)) decline("unreachable value")
                    f.returned.add(Builtins.unit)
                }
                return e
            }
            if (wanted != null && !infer.sub(Builtins.unit, wanted)) decline("type mismatch")
            f.returned.add(Builtins.unit)
            return e
        }
        if (loose && e.type != Builtins.unit) decline("lambda for the Unit of a Java type")
        if (wanted != null) { if (!infer.takes(wanted, e.type)) decline("type mismatch") }
        f.returned.add(e.type)
        val body = (e as Block).body
        val value = body.last()
        // K2 gives a type parameter `Any` for the null of a call that waits for a lambda of its own.
        if (wanted is VarType && wanted.v.bounds > 0 && (e.type is VarType || value is Block && value.elvis) && (last until ast.next(last)).any { ast.kind(it) == LAMBDA_EXPRESSION }) later { if (infer.zonk(e.type).isClass("kotlin/Nothing") || nothing(wanted.v)) decline("lambda that gives null") }
        return Block(body.dropLast(1) + (if (value.type.isClass("kotlin/Nothing") && !value.type.nullable) Discard(value) else Return(f, value).also { it.line = value.line }), Builtins.nothing)
    }

    /** Whether only the lambda of a function can tell what it gives, through what the lambda does with its input. */
    private fun builds(fn: FunctionSymbol): Boolean {
        val p = (fn.result as? ParamType)?.param?.takeIf { it in fn.typeParams } ?: return false
        val (lambdas, others) = (fn.params.map { it.vararg ?: it.type } + listOfNotNull(fn.receiver)).partition { it.classType?.symbol is FunctionClass }
        return others.none { mentions(it, p) } && lambdas.any { t -> t.classType!!.args.dropLast(1).any { it.type is ClassType && mentions(it.type, p) } }
    }

    /** K2 takes the Unit of a lambda for the type that a builder call in its last statement looks for. */
    private fun unbuilt(e: Expr?, n: Int) {
        when (val r = e?.real) {
            is Block -> unbuilt(r.body.lastOrNull(), n)
            is Discard -> unbuilt(r.value, n)
            is Return -> unbuilt(r.value, n)
            is If -> { unbuilt(r.then, n); unbuilt(r.otherwise, n) }
            is Try -> { unbuilt(r.body, n); r.catches.forEach { unbuilt(it.body, n) } }
            is Call -> {
                val p = (r.fn.result as? ParamType)?.param?.takeIf { it in r.fn.typeParams } ?: return
                if (builds(r.fn) && !(n until ast.next(n)).any { ast.kind(it) == TYPE_ARGUMENT_LIST && ast.kind(ast.parent(it)) == CALL_EXPRESSION }) decline("builder call for the Unit of a lambda")
                // What `let` gives is what its lambda gives.
                for ((i, q) in r.fn.params.withIndex()) if ((q.type as? ParamType)?.param === p) unbuilt(r.args.getOrNull(i), n) else if ((q.type.classType?.takeIf { it.symbol is FunctionClass }?.args?.last()?.type as? ParamType)?.param === p) (r.args.getOrNull(i)?.real as? LambdaExpr)?.let { unbuilt(it.frame.body, n) }
            }
            else -> Unit
        }
    }

    /** Whether all that a variable has to take is null. Its own bound can stand among that once it has a type. */
    private fun nothing(v: InferVar): Boolean {
        val seen = LinkedHashSet<InferVar>()
        val taken = ArrayList<Type>()
        fun visit(u: InferVar) { if (seen.add(u)) for (t in u.lowers) if (t is VarType) visit(t.v) else if (t != u.fixed || t !in u.uppers.take(u.bounds)) taken.add(t) }
        visit(v)
        return taken.isNotEmpty() && taken.all { it.isClass("kotlin/Nothing") }
    }

    /** Whether the last thing in the code is one that never gives a value, which K2 wants to see in an anonymous function. */
    private fun leaves(e: Expr?, branch: Boolean = false): Boolean = when (val r = e?.real) {
        is Block -> leaves(r.body.lastOrNull(), branch)
        is Discard -> leaves(r.value, branch)
        is If -> leaves(r.then, true) && leaves(r.otherwise, true)
        is Try -> leaves(r.body, true) && r.catches.all { leaves(it.body, true) }
        is Return, is Throw, is Jump, is NoMatch -> true
        is Call -> !branch && r.type.isClass("kotlin/Nothing") && !r.type.nullable
        else -> false
    }

    private fun anonymousFunction(n: Int, expected: Type?): Expr {
        val list = ast.child(n, VALUE_PARAMETER_LIST)
        for (p in ast.children(list, VALUE_PARAMETER)) if (!ast.has(p, TYPE_REFERENCE) || ast.has(p, EQ) || ast.has(p, MODIFIER_LIST)) decline("anonymous function parameter")
        if (ast.has(n, TYPE_PARAMETER_LIST) || ast.has(n, MODIFIER_LIST) || !ast.has(n, BLOCK) && !ast.has(n, EQ)) decline("anonymous function form")
        val fn = module.function(file, n, null, scope)
        val f = Frame(frame, frame.owner, frame.name)
        f.isLambda = true
        f.isAnonymousFunction = true
        f.symbol = fn
        f.label = ""
        f.closure = n
        val before = flow
        flow = inClosure(n)
        val result = nested(f) { functionBody(fn, n, f) }
        if (ast.has(n, BLOCK) && result != Builtins.unit && !leaves(f.body)) decline("anonymous function without a last value")
        flow = before
        val inputs = listOfNotNull(fn.receiver) + fn.params.map { it.type }
        return LambdaExpr(f, ClassType(library.classOrNull("kotlin/Function${inputs.size}")!!, (inputs + result).map { Arg(Variance.INV, it) }, false, fn.receiver != null))
    }

    private fun classLiteral(n: Int): Expr {
        val operand = ast.first(n)
        if (ast.has(n, QUEST)) decline("nullable class literal")
        val kClass = library.classOrNull("kotlin/reflect/KClass")!!
        fun literal(t: Type) = ClassLit(t, null, ClassType(kClass, listOf(Arg(Variance.INV, t)), false))
        if (ast.kind(operand) == REFERENCE_EXPRESSION || ast.kind(operand) == DOT_QUALIFIED_EXPRESSION && simplePath(operand)) {
            if (ast.kind(operand) == REFERENCE_EXPRESSION) (module.classifier(ast.name(operand), scope) as? TypeParam)?.let {
                if (!it.reified || localShadows(ast.name(operand))) decline("class literal of a type parameter")
                return literal(definite(it.type))
            }
            val e = resolve(operand, null, false)
            if (e is Qualifier) {
                val c = e.symbol ?: decline("package class literal")
                checkUse(c)
                return literal(e.alias?.let { a -> module.instantiate(a, a.params.map { Arg(Variance.STAR, Builtins.anyOrNull) }, scope, file) as? ClassType ?: decline("class literal of an alias") } ?: if (c.id == "kotlin/Array") ClassType(c, listOf(Arg(Variance.STAR, Builtins.anyOrNull)), false) else if (c.params.isEmpty()) c.plain(false) else ClassType(c, c.params.map { Arg(Variance.STAR, Builtins.anyOrNull) }, false))
            }
            return bound(e, kClass)
        }
        if (ast.kind(operand) == CALL_EXPRESSION && ast.has(operand, TYPE_ARGUMENT_LIST) && !ast.has(operand, VALUE_ARGUMENT_LIST) && !ast.has(operand, LAMBDA_ARGUMENT)) return literal(arrayType(module, ast, operand, scope, ::typeAt))
        if (ast.kind(operand) == DOT_QUALIFIED_EXPRESSION && ast.last(operand).let { ast.has(it, TYPE_ARGUMENT_LIST) && !ast.has(it, VALUE_ARGUMENT_LIST) && !ast.has(it, LAMBDA_ARGUMENT) }) decline("generic class literal")
        return bound(full(operand, null), kClass)
    }

    private fun localShadows(name: String): Boolean = generateSequence(scope) { it.parent }.any { it is LocalScope && name in it.variables }

    private fun bound(e: Expr, kClass: ClassSymbol): Expr {
        settle(e)
        if (admitsNull((infer.zonk(e.type) as? FlexType)?.lower ?: e.type)) decline("class literal of a nullable value")
        val t = infer.zonk(e.type).let { if (it is LitType) it.default() else if (it is FlexType) it.lower else it }
        e.type = t
        return ClassLit(null, e, ClassType(kClass, listOf(Arg(Variance.OUT, t)), false))
    }

    /** What a callable reference can name, with the value it is bound to. The [view] of an [aliased] class has all its type arguments. */
    private class Named(val symbol: CallableSymbol, val view: ClassType?, val bound: Expr?, val self: Type?, val holder: ClassSymbol? = null, val aliased: Boolean = false)

    /** `::f`, `x::f` and `C::f`. Null when nothing matches [wanted]. */
    override fun reference(n: Int, wanted: Type?): Expr? {
        val right = ast.last(n)
        if (ast.kind(right) != REFERENCE_EXPRESSION) decline("callable reference form")
        val name = ast.name(right)
        val left = ast.first(n).let { if (ast.kind(it) == COLONCOLON) -1 else it }
        if (left < 0 && module.classifier(name, scope) is TypeParam) decline("reference to a type parameter")
        val levels = if (left < 0) namedHere(name) else namedOn(left, ast.has(n, QUEST), name, wanted)
        val fits = chosen(levels, wanted)
        if (fits.isEmpty()) return null
        val best = fits.entries.singleOrNull { a -> fits.all { b -> a.key === b.key || narrower(a, b) } }?.key ?: decline("ambiguous reference")
        checkUse(best.symbol)
        (best.symbol as? FunctionSymbol)?.takeIf { it.intrinsic == "sam" }?.result?.classType?.symbol?.let { c ->
            if (c.origin == Origin.JAVA) decline("reference to a functional interface constructor of Java")
            if (!module.visible(c, scope, file)) decline("invisible class")
            checkUse(c)
            checkUse(single(c)!!.symbol)
        }
        if (best.bound?.let { building(it.type) } == true) decline("reference in builder inference")
        reached(best.symbol, best.bound, best.bound.takeIf { best.symbol.receiver != null })
        val found = referenceTo(best, wanted, open)!!
        val own = file.localNames.of(n)
        when (val e = if (found is SamWrap) found.value else found) { is FunctionRef -> e.name = own; is PropertyRef -> e.name = own; else -> Unit }
        return found
    }

    /** What fits from the first level that has anything. One of low priority counts only if no other level has a normal one. */
    private fun chosen(levels: Sequence<List<Named>>, wanted: Type?): Map<Named, Expr> {
        var spare = emptyMap<Named, Expr>()
        for (level in levels) {
            val fits = fitting(level, wanted)
            val normal = if (fits.keys.none { it.symbol.lowPriority }) fits else fits.filterKeys { !it.symbol.lowPriority }
            if (normal.isNotEmpty()) return normal
            if (spare.isEmpty()) spare = fits
        }
        return spare
    }

    private fun fitting(level: List<Named>, wanted: Type?): Map<Named, Expr> {
        val fits = LinkedHashMap<Named, Expr>()
        for (r in level.distinctBy { it.symbol }) infer.check { referenceTo(r, wanted, ArrayList())?.let { fits[r] = if (it is SamWrap) it.value else it } != null }
        return fits
    }

    /** Whether everything that [a] takes suits [b] too, but not the other way round. Of equals the one that is used as it is wins. */
    private fun narrower(a: Map.Entry<Named, Expr>, b: Map.Entry<Named, Expr>): Boolean {
        val x = a.value as? FunctionRef ?: return false
        val y = b.value as? FunctionRef ?: return false
        if (x.fn.typeParams.isNotEmpty() || y.fn.typeParams.isNotEmpty()) return narrower(x, y)
        fun inputs(r: Named, e: FunctionRef): List<Type> {
            val values = if (r.self == null) e.inputs else e.inputs.drop(1)
            return listOfNotNull(e.fn.receiver ?: r.self ?: r.bound?.type) + values.map { it.type }
        }
        fun below(x: List<Type>, y: List<Type>) = x.size == y.size && infer.check { x.indices.all { infer.sub(x[it], y[it]) } }
        val there = inputs(a.key, x)
        val other = inputs(b.key, y)
        if (there.any { it.mentionsVar() } || other.any { it.mentionsVar() }) return false
        return below(there, other) && (!below(other, there) || !x.reshaped && y.reshaped)
    }

    /** The same for generic functions without a receiver. Of equals the one without varargs and with fewer defaults wins. */
    private fun narrower(x: FunctionRef, y: FunctionRef): Boolean {
        fun simple(e: FunctionRef) = e.fn.owner == null && e.fn.receiver == null
        if (!simple(x) || !simple(y) || x.taken.size != y.taken.size) return false
        fun below(a: FunctionRef, b: FunctionRef) = infer.check {
            val general = Subst.of(b.fn.typeParams, b.fn.typeParams.map { InferVar(it).type })
            b.fn.typeParams.all { p -> p.bounds.all { it == Builtins.anyOrNull || infer.sub(general(ParamType(p, false)), general(it)) } } &&
                a.taken.indices.all { infer.sub(a.taken[it], general(b.taken[it])) }
        }
        fun varargs(e: FunctionRef) = e.fn.params.any { it.vararg != null }
        fun defaults(e: FunctionRef) = e.fn.params.count { it.vararg == null } - e.taken.size
        return below(x, y) && (!below(y, x) || if (varargs(x) != varargs(y)) !varargs(x) else !varargs(x) && defaults(x) < defaults(y))
    }

    /** What the reference [n] can mean for the type, from the first level that has anything. Null if that is not known [yet], since a vararg takes different numbers of values. */
    private fun meanings(n: Int, wanted: Type, yet: Boolean = false): Collection<Expr>? {
        val right = ast.last(n)
        if (ast.kind(right) != REFERENCE_EXPRESSION) decline("callable reference form")
        val left = ast.first(n).let { if (ast.kind(it) == COLONCOLON) -1 else it }
        val name = ast.name(right)
        val levels = if (left < 0) namedHere(name) else namedOn(left, ast.has(n, QUEST), name, wanted)
        var open = false
        fun varies(r: Named) = r.symbol.let { s -> s is FunctionSymbol && s.params.any { it.vararg != null } }
        val fits = chosen(if (yet) levels.takeWhile { level -> level.none(::varies).also { if (!it) open = true } } else levels, wanted)
        return if (open) null else fits.values
    }

    override fun single(n: Int, wanted: Type): Boolean = meanings(n, wanted, true)?.size == 1

    /** Whether the reference [n] can stand where the type is asked for, as far as that is known by now. */
    override fun fits(n: Int, wanted: Type): Boolean = meanings(n, wanted, true)?.isEmpty() != true

    override fun fit(n: Int, wanted: Type): Fit {
        val fits = meanings(n, wanted)!!.map { if (it !is FunctionRef || !it.adapted) Fit.AS_IS else if (it.reshaped) Fit.RESHAPED else Fit.IGNORES_RESULT }
        if (fits.isEmpty()) return Fit.NOT
        return if (fits.all { it == fits[0] }) fits[0] else decline("overload by reference")
    }

    private fun namedHere(name: String): Sequence<List<Named>> = sequence {
        for (step in tower()) when (step) {
            is LocalStep -> (step.scope as? LocalScope)?.let { s ->
                if (name in s.variables) decline("reference to a variable")
                yield(s.functions[name].orEmpty().filter { it.receiver == null }.map { Named(it, null, null, null) } + created(s.classes[name]))
            }
            is SelfStep -> {
                val self = valueOf(step)
                yield(namedIn(self.type, name, self, null))
                yieldAll(namedExtensions(self.type, name, self))
            }
            is StaticStep -> yield(namedStatic(step.owner, name))
            is FileStep -> {
                val s = step.scope
                var found = s.classifier(name)
                var at = if (found == null) -1 else s.classifierLevel(name)
                val properties = s.propertyLevels(name)
                for ((i, level) in s.functionLevels(name).withIndex()) {
                    yield((level + properties[i]).filter { it.receiver == null }.map { topLevel(it) } + if (i == at) created(found) else emptyList())
                    if (i == at) s.behind(name, found, i)?.let { found = it; at = i + 1 }
                }
            }
        }
    }

    /** The class with the name in the class that the node [around] names, or in scope if that is -1. */
    private fun written(around: Int, name: String): ClassSymbol? {
        if (around < 0) return module.classifier(name, scope) as? ClassSymbol
        val outer = when (ast.kind(around)) {
            REFERENCE_EXPRESSION -> ast.name(around).let { n -> if (tower().any { it is LocalStep && (it.scope as? LocalScope)?.variables?.containsKey(n) == true }) null else written(-1, n) }
            DOT_QUALIFIED_EXPRESSION -> ast.last(around).let { if (ast.kind(it) == REFERENCE_EXPRESSION) written(ast.first(around), ast.name(it)) else null }
            else -> null
        }
        if (outer != null && !module.visible(outer, scope, file)) decline("invisible class")
        return outer?.nested(name)
    }

    private fun namedOn(left: Int, nullable: Boolean, name: String, wanted: Type?): Sequence<List<Named>> {
        // The class with type arguments, which can be a nested one.
        val named = if (ast.kind(left) == DOT_QUALIFIED_EXPRESSION) ast.last(left) else left
        val generic = ast.kind(named) == CALL_EXPRESSION && ast.has(named, TYPE_ARGUMENT_LIST) && !ast.has(named, VALUE_ARGUMENT_LIST) && !ast.has(named, LAMBDA_ARGUMENT)
        val e = if (generic) null else resolve(left, null, false)
        ((e as? Deferred)?.actual ?: e)?.real?.let { if (it is FunctionRef && it.fn.typeParams.any { p -> it.fn.receiver?.let { r -> mentions(r, p) } != true }) decline("reference to a reference with a type of its own") }
        if (e != null && e !is Qualifier) {
            if (nullable) decline("nullable bound reference")
            val value = settle(e)
            if (value.type is LitType) value.type = (value.type as LitType).default()
            return namedOnValue(value, name)
        }
        val c: ClassSymbol
        val type: ClassType
        // A member of a class with projected arguments must not mention its type parameters.
        fun checkStars(c: ClassSymbol, args: List<Arg>) {
            if (args.any { it.variance != Variance.INV } && c.allFunctions(name).map { it.symbol }.plus(c.allProperties(name).map { it.symbol }).any { s ->
                    s.owner!!.params.isNotEmpty() && (listOfNotNull(s.receiver) + (if (s is FunctionSymbol) s.params.map { it.type } + s.result else listOf((s as PropertySymbol).type))).any { t -> Subst.of(s.owner!!.params, s.owner!!.params.map { Builtins.unit })(t) != t }
                }) decline("projected type argument")
        }
        if (e is Qualifier) {
            c = e.symbol ?: decline("package reference")
            if (c.isObject && !nullable) return namedOnValue(settle(instance(e)), name)
            val target = e.alias?.takeIf { it.params.isEmpty() }?.target as? ClassType
            if (c.params.isNotEmpty() && target == null) decline("reference on a raw class")
            type = target?.with(target.nullable || nullable) as ClassType? ?: c.plain(nullable)
            checkStars(c, type.args)
        } else {
            c = written(if (named == left) -1 else ast.first(left), calleeText(named)) ?: decline("generic class reference")
            if (!module.visible(c, scope, file)) decline("invisible class")
            val args = ast.children(ast.child(named, TYPE_ARGUMENT_LIST), TYPE_PROJECTION).map {
                if (ast.has(it, MODIFIER_LIST)) decline("projected type argument")
                if (ast.has(it, MUL)) Arg(Variance.STAR, Builtins.anyOrNull) else Arg(Variance.INV, typeAt(ast.child(it, TYPE_REFERENCE)))
            }
            checkStars(c, args)
            if (args.size != c.params.size || c.inner) decline("type argument count")
            type = ClassType(c, args, nullable)
            file.bodies.checkBounds(type)
        }
        return sequence {
            val static = namedStatic(c, name)
            if (e !is Qualifier && c.companion?.let { k -> k.allFunctions(name).isNotEmpty() || k.allProperties(name).isNotEmpty() } == true) decline("reference to a companion member")
            val companion = c.companion?.takeIf { e is Qualifier }?.let { objectRef(it) }?.let { o -> namedOnValue(o, name).flatten().filter { possible(it, o.type as ClassType) }.toList() }.orEmpty()
            val own = namedIn(type, name, null, type)
            if (companion.isNotEmpty()) {
                val inputs = wanted?.let { functionType(infer.zonk(it), null) }?.let { it.args.size - 1 } ?: 0
                fun fits(r: Named) = !(r.self == null && r.symbol is FunctionSymbol && r.symbol.params.size < inputs) && infer.check { referenceTo(r, wanted, ArrayList()) != null }
                if ((static + own).any(::fits) && companion.any(::fits)) decline("reference to a companion member")
            }
            yield(static)
            yield(own)
            yieldAll(namedExtensions(type, name, null))
            yield(companion)
        }
    }

    /** Whether the receiver of an extension can take an object of the class. */
    private fun possible(r: Named, type: ClassType): Boolean =
        r.symbol.receiver?.let { (if (it is FlexType) it.lower else it) as? ClassType }?.let { type.symbol.ancestry.containsKey(it.symbol) } != false

    private fun namedOnValue(value: Expr, name: String): Sequence<List<Named>> = sequence {
        if (!mayBeNull(value.type)) yield(namedIn(value.type, name, value, null))
        yieldAll(namedExtensions(value.type, name, value))
    }

    /** Members of a type and the constructors of its inner classes. */
    private fun namedIn(t: Type, name: String, bound: Expr?, self: Type?): List<Named> {
        if (mayBeNull(t)) return emptyList()
        val inner = memberTypes(t).flatMap { m -> m.symbol.ancestry.keys }.firstNotNullOfOrNull { it.innerNamed(name) }
        val view = inner?.let { c -> memberTypes(t).firstNotNullOfOrNull { infer.view(it, c.outer!!) } }
        fun holder(s: CallableSymbol) = memberTypes(t).firstOrNull { it.symbol.ancestry.containsKey(s.owner!!) }?.symbol
        return members(t, name) { c, m -> c.allFunctions(m) }.filter { (f, _) -> f.receiver == null && canSee(f, bound) }.map { (f, o) -> Named(f, o, bound, self, holder(f)) } +
            members(t, name) { c, m -> c.allProperties(m) }.filter { (p, _) -> p.receiver == null && canSee(p, bound) }.map { (p, o) -> Named(p, o, bound, self, holder(p)) } +
            inner?.constructors.orEmpty().filter { canSee(it, null) }.map { Named(it, view, bound, self) }
    }

    /** Extensions for a value of the type. The language has no references to extensions that are members. */
    private fun namedExtensions(t: Type, name: String, bound: Expr?): Sequence<List<Named>> = sequence {
        val self = if (bound == null) t else null
        fun member(c: ClassType) {
            if (members(c, name) { k, m -> k.allFunctions(m) }.any { it.first.receiver != null } || members(c, name) { k, m -> k.allProperties(m) }.any { it.first.receiver != null })
                decline("reference to a member extension")
        }
        for (step in tower()) when (step) {
            is LocalStep -> (step.scope as? LocalScope)?.let { s -> yield(s.functions[name].orEmpty().filter { it.receiver != null }.map { Named(it, null, bound, self) }) }
            is SelfStep -> if (!admitsNull(valueOf(step).type)) memberTypes(valueOf(step).type).forEach { member(it) }
            is StaticStep -> Unit
            is FileStep -> {
                val properties = step.scope.propertyLevels(name)
                for ((i, level) in step.scope.functionLevels(name).withIndex())
                    yield((level + properties[i]).filter { it.receiver != null }.map { if (it.owner != null) decline("reference to a member extension"); Named(it, null, bound, self) })
            }
        }
    }

    private fun namedStatic(c: ClassSymbol, name: String): List<Named> =
        (staticFunctions(c, name) + staticProperties(c, name)).map { Named(it, null, null, null, if (c.origin == Origin.JAVA) c else null) } + created(c.nested(name)?.takeIf { !it.inner } ?: c.alias(name))

    /** A function imported from an object is bound to the object. */
    private fun topLevel(s: CallableSymbol): Named = holder(s).let { o -> Named(s, o?.first, o?.second, null) }

    private fun created(found: Any?): List<Named> {
        if (found is AliasSymbol) checkUse(found)
        var view: ClassType? = null
        val c = when (found) {
            is ClassSymbol -> found
            // Another name for the class with its parameters as they are, like `ArrayList`.
            is AliasSymbol -> (found.target as? ClassType)?.takeIf { t -> found.params.isNotEmpty() && t.symbol.origin == Origin.JAVA && t.args.size == found.params.size && t.args.withIndex().all { (i, a) -> a.variance == Variance.INV && a.type == found.params[i].type } }?.symbol ?:
                (found.target as? ClassType)?.takeIf { t -> found.params.isEmpty() && t.args.all { it.variance == Variance.INV } }?.also { view = it }?.symbol ?: decline("constructor through an alias")
            else -> return emptyList()
        }
        if (c.isInterface) return if (c.functional) listOf(Named(samConstructor(c), null, null, null)) else emptyList()
        if (c.inner) decline("inner constructor reference")
        if (!module.visible(c, scope, file)) decline("invisible class")
        return c.constructors.filter { !c.isObject && canSee(it, null) }.map { Named(it, view, null, null, aliased = view != null) }
    }

    /** Checks the target against the expected type. Its type parameters become variables, which go to [vars]. */
    private fun referenceTo(r: Named, wanted: Type?, vars: MutableList<InferVar>): Expr? {
        val s = r.symbol
        if (reach() > 0) { copied(s); if (s.origin == Origin.SOURCE && s.visibility != Visibility.LOCAL && reachOf(s) == 0) decline("reference to a private declaration in an inline function") }
        if (s.visibility != Visibility.LOCAL && s.owner.let { it !is SourceClass || it.home == null } && !effective(s).covers(limits().effective)) decline("reference to a hidden declaration in an inline function")
        val outer = r.view?.let { if (s is FunctionSymbol && s.isConstructor) Subst.of(it.symbol.params, it.args.map { a -> a.type }) else substOf(it) } ?: Subst.NONE
        val generic = if (r.aliased) emptyList() else if (s is FunctionSymbol && s.isConstructor) s.owner!!.let { o -> if (o.inner) o.params.dropLast(o.outer!!.params.size) else o.params } else s.typeParams
        val fresh = generic.map { InferVar(it, s) }
        val subst = if (fresh.isEmpty()) outer else Subst.of(generic, fresh.map { it.type }).let { if (outer === Subst.NONE) it else it.then(outer) }
        for ((i, p) in generic.withIndex()) for (b in p.bounds) if (b != Builtins.anyOrNull && !infer.sub(fresh[i].type, subst(b))) return null
        for (v in fresh) v.bounds = v.uppers.size
        if (s.receiver != null && !infer.sub(r.self ?: r.bound!!.type, subst(s.receiver!!))) return null
        val e = if (s is PropertySymbol) propertyReference(s, r, subst, wanted) else functionReference(s as FunctionSymbol, r, subst, fresh.map { it.type }, wanted)
        if (e != null) vars.addAll(fresh)
        if (e != null && wanted != null && s is FunctionSymbol && s.origin == Origin.KOTLIN && s.name in searches && s.pack == "kotlin/collections") for (v in fresh) {
            if (vars === open) later { found(v, infer.zonk(v.type)) } else infer.solve(v)?.let { found(v, it) }
        }
        return e
    }

    /** The type of the bound value [e], which cannot be null unless the function has a [receiver] type that says so. */
    private fun taken(e: Expr, receiver: Type?): Type = infer.zonk(e.type).let { if (it !is FlexType || receiver != null && admitsNull(receiver)) e.type else definite(it) }

    private fun propertyReference(p: PropertySymbol, r: Named, subst: Subst, wanted: Type?): Expr? {
        if (p.isStatic || p.javaGetter != null || p.contexts > 0) decline("property reference form")
        if (module.options.progressive && p.name == "javaClass" && p.jvmOwner == "kotlin/jvm/JvmClassMappingKt") decline("reference to javaClass")
        val inputs = listOfNotNull(r.self)
        val mutable = p.isVar && canSee(p, r.bound, p.setterVisibility)
        val id = "kotlin/reflect/K" + (if (mutable) "Mutable" else "") + "Property${inputs.size}"
        val t = ClassType(library.classOrNull(id)!!, (inputs + subst(p.type)).map { Arg(Variance.INV, it) }, false)
        val c = wanted?.classType?.takeIf { it.symbol !is FunctionClass && samType(it) != null }
        if (wanted != null && !infer.sub(t, if (c == null) wanted else samType(c)!!)) return null
        shadowed(p, r.bound)
        val e = PropertyRef(p, r.bound, t).also { it.taken = r.bound?.let { b -> taken(b, p.receiver?.let(subst::invoke)) }; it.owner = r.view; it.holder = r.holder }
        return if (c == null) e else SamWrap(e, ClassType(c.symbol, c.args.map { Arg(Variance.INV, if (it.variance == Variance.STAR) Builtins.anyOrNull else it.type) }, false))
    }

    private fun functionReference(f: FunctionSymbol, r: Named, subst: Subst, typeArgs: List<Type>, wanted: Type?): Expr? {
        if (f.contexts > 0) decline("reference to a function with context parameters")
        if (f.intrinsic != null && f.origin != Origin.SOURCE && f.owner == null && f.intrinsic != "toString" && f.intrinsic != "enumValueOf" && f.intrinsic != "sam") decline("reference to an intrinsic")
        if (f.isConstructor && f.owner!!.modality.let { it == Modality.ABSTRACT || it == Modality.SEALED }) decline("instance of an abstract class")
        val self = listOfNotNull(r.self)
        val target = wanted?.let { functionType(infer.zonk(it), null) }
        val reflective = target?.symbol?.id?.startsWith("kotlin/reflect/") == true
        if (f.isSuspend && target != null && !target.symbol.isSuspendFunction) return null
        if (f.composable) {
            if (target == null) decline("reference to a composable function without an expected type")
            if (!target.symbol.isComposableFunction) return null
        }
        if (f.isSuspend && f.isInline) decline("reference to an inline suspend function")
        val converted = !f.isSuspend && target?.symbol?.isSuspendFunction == true
        val result = subst(f.result)
        val inputs = ArrayList<Type>(self)
        val values = arrayOfNulls<Expr>(f.params.size)
        val locals = ArrayList<Local>()
        val taken = ArrayList<Type>()
        fun input(t: Type): Expr = Local("p${locals.size}", t, false).let { l -> locals.add(l); GetLocal(l, t) }
        val receiver = r.self?.let { input(it) }
        var adapted = converted
        var spreads = false
        var unit = false
        var reshaped = converted
        if (target == null) for ((i, p) in f.params.withIndex()) { val t = subst(p.type); inputs.add(t); taken.add(p.type); values[i] = input(t) }
        else {
            val given = target.args.dropLast(1).drop(self.size)
            if (target.args.size - 1 < self.size) return null
            val items = ArrayList<Expr>()
            var at = 0
            for ((i, a) in given.withIndex()) {
                val p = f.params.getOrNull(at) ?: return null
                var t = subst(p.type)
                if (p.vararg != null) {
                    val g = infer.zonk(a.type)
                    if (g is VarType || g.symbol is FunctionClass) decline("vararg reference to an open type")
                    if (items.isEmpty() && g is ClassType && isArray(g.symbol)) values[at++] = input(t)
                    else {
                        t = subst(p.vararg)
                        items.add(input(t))
                        taken.add(p.vararg)
                        if (i < given.lastIndex && at < f.params.lastIndex) decline("vararg before other parameters in a reference")
                    }
                } else values[at++] = input(t)
                inputs.add(t)
                if (taken.size < inputs.size - self.size) taken.add(p.type)
            }
            for ((i, p) in f.params.withIndex()) if (values[i] == null) {
                if (p.vararg != null && (i == at && items.isNotEmpty() || !f.hasDefault(i))) {
                    values[i] = ArrayOf(subst(p.vararg), if (i == at) items else emptyList(), BooleanArray(if (i == at) items.size else 0), subst(p.type))
                    spreads = true
                } else if (!f.hasDefault(i)) return null
                adapted = true
                reshaped = true
            }
            if (infer.zonk(target.args.last().type) == Builtins.unit && infer.zonk(result) != Builtins.unit) {
                // K2 takes a result that is open for Unit, and does not ignore it.
                if (infer.zonk(result) is VarType) { if (!infer.sub(result, Builtins.unit)) decline("reference with ignored result") }
                else {
                    adapted = true
                    unit = true
                }
            }
            if (converted && reflective) return null
            if (unit && f.isSuspend) decline("reference to a suspend function with ignored result")
            if (adapted && reflective) decline("adapted reference as a KFunction")
        }
        val suspends = f.isSuspend || converted
        if (inputs.size > MOST_INPUTS) decline("large function type")
        val plain = ClassType(if (f.composable) library.composableFunction(inputs.size) else library.classOrNull((if (suspends) "kotlin/coroutines/SuspendFunction" else "kotlin/Function") + inputs.size)!!, (inputs + if (unit) Builtins.unit else result).map { Arg(Variance.INV, it) }, false)
        val t = if (adapted || f.composable) plain else ClassType(library.classOrNull((if (suspends) "kotlin/reflect/KSuspendFunction" else "kotlin/reflect/KFunction") + inputs.size)!!, plain.args, false, ext = f.receiver != null && r.self != null)
        val sam = target != null && wanted.classType!!.symbol !is FunctionClass
        if (wanted != null && !(if (sam) infer.sub(plain, target) else infer.sub(t, wanted))) return null
        val bound = r.bound?.let { Local("receiver", taken(it, f.receiver?.let(subst::invoke)), false) }
        val from = receiver ?: bound?.let { GetLocal(it, it.type) }
        val types = f.params.map { subst(it.type) }
        val creates = f.intrinsic == "sam"
        if (creates && (adapted || sam)) decline("adapted reference to a functional interface constructor")
        val call: Expr = if (creates) SamWrap(values[0]!!, result) else if (f.isConstructor) New(f, from, values, result).also { it.paramTypes = types }
        else Call(called(f, values), if (f.owner != null && !f.isStatic) from else null, if (f.receiver != null) from else null, values, result, typeArgs).also {
            it.paramTypes = types
            it.receiverType = f.receiver?.let { x -> subst(x) }
            it.owner = r.view
        }
        unsafely(f, f.params.map { it.type }, r.bound, r.view)
        val e = FunctionRef(f, r.bound, t, locals, bound, if (unit) Discard(call) else call, (if (spreads) 2 else 0) + (if (converted) 4 else 0) + if (unit) 8 else 0, adapted)
        // A builtin member that a class of Java has is a method of that class.
        e.holder = r.holder ?: if (f.origin != Origin.BUILTIN) null else listOfNotNull(r.view, r.self, r.bound?.type).flatMap { t -> memberTypesOf(infer.zonk(t)) }.firstOrNull { javaMethod(it.symbol, f) != null }?.symbol
        e.reshaped = reshaped
        e.taken = taken
        if (!sam) return e
        val c = wanted.classType!!.with(false) as ClassType
        if (c.symbol.origin != Origin.JAVA) return SamWrap(e, ClassType(c.symbol, c.args.map { Arg(Variance.INV, if (it.variance == Variance.STAR) Builtins.anyOrNull else it.type) }, false))
        e.sam = c
        e.type = c
        return e
    }
}

/** What only hands on the value in it. */
private val handed = KindSet(LAMBDA_ARGUMENT, VALUE_ARGUMENT, VALUE_ARGUMENT_LIST, PARENTHESIZED)
private val conditionKinds = KindSet(WHEN_CONDITION_WITH_EXPRESSION, WHEN_CONDITION_IS_PATTERN, WHEN_CONDITION_IN_RANGE)

/** Whether the declaration itself gives the property a value. */
internal fun PropertySymbol.initialized(): Boolean = file!!.ast.has(node, EQ)
