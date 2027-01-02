package org.jetbrains.kotlin.direct

/** A property read through a stable path. */
data class PropKey(val base: Any?, val prop: PropertySymbol)

/** Stands for what is null in [of], whatever its type says. Remains when a check finds that it is not. */
data class Nulled(val of: Any)

typealias Facts = List<Pair<Any, Type>>

/** What follows for other values when a variable is `true`, is `false` or is not null. */
data class Implied(val yes: Facts, val no: Facts, val some: Facts) {
    fun isEmpty(): Boolean = yes.isEmpty() && no.isEmpty() && some.isEmpty()
    fun without(gone: (Any) -> Boolean) = Implied(yes.filter { !gone(it.first) }, no.filter { !gone(it.first) }, some.filter { !gone(it.first) })
}

/**
 * What is known at one point of a body. [facts] gives extra types of stable
 * values. [assigned] and [touched] are the variables without an initializer
 * that are assigned on every and on some path to this point, and [written]
 * those assigned anywhere before it. A [dead] point is unreachable and joins
 * as the identity. [implied] says what else is known once a variable is.
 */
class Flow(
    val facts: Map<Any, List<Type>>, val assigned: Set<Any>, val touched: Set<Any>, val dead: Boolean = false, val written: Set<Any> = touched,
    val implied: Map<Local, Implied> = emptyMap(),
) {
    fun learn(key: Any?, type: Type): Flow {
        if (key == null || dead) return this
        val known = facts[key].orEmpty()
        if (type in known) return this
        val here = Flow(if (type == Builtins.nothingOrNull && key !is Nulled) facts + (key to known + type) + (Nulled(key) to listOf(type)) else facts + (key to known + type), assigned, touched, false, written, implied)
        return if (key is Local && key.raced.isEmpty() && !admitsNull(type)) implied[key]?.some?.let(here::learn) ?: here else here
    }

    fun learn(facts: Facts): Flow = facts.fold(this) { f, (key, type) -> f.learn(key, type) }

    /** What is known here and not at [base]. */
    fun since(base: Flow): Facts = if (dead) emptyList() else facts.flatMap { (key, types) -> val old = base.facts[key].orEmpty(); types.filter { it !in old }.map { key to it } }

    fun imply(l: Local, i: Implied): Flow = if (dead || i.isEmpty()) this else Flow(facts, assigned, touched, dead, written, implied + (l to i))

    /** Drops all that depends on a key for which [gone] holds. */
    private fun drop(gone: (Any) -> Boolean): Flow {
        val kept = facts.filterKeys { !gone(it) }
        val left = if (implied.isEmpty()) implied else implied.filterKeys { !gone(it) }.mapValues { (_, i) -> i.without(gone) }.filterValues { !it.isEmpty() }
        return if (kept.size == facts.size && left == implied) this else Flow(kept, assigned, touched, dead, written, left)
    }

    fun forget(key: Any): Flow = drop { dependsOn(it, key) }

    fun forgetNames(names: Set<String>): Flow = if (names.isEmpty()) this else drop { root(it).let { r -> r is Local && r.isVar && r.name in names } }

    fun forgetVars(): Flow = drop { root(it).let { r -> r is Local && r.isVar } }

    /** An assignment that nothing reaches does not count. */
    fun assign(key: Any): Flow = if (dead) this else Flow(facts, assigned + key, touched + key, false, written + key, implied)
    fun end(): Flow = Flow(facts, assigned, touched, true, written, implied)

    /** What holds after either of two paths. [shared] finds what the types of a value on both have in common. */
    fun join(other: Flow, shared: (List<Type>, List<Type>) -> List<Type>): Flow {
        val all = if (written === other.written) written else written + other.written
        // Behind two jumps only what both know is left.
        if (dead) return if (other.dead) Flow(if (facts === other.facts) facts else facts.mapValues { (key, types) -> types.filter { it in other.facts[key].orEmpty() } }.filterValues { it.isNotEmpty() }, assigned, touched + other.touched, true, all, implied) else Flow(other.facts, other.assigned, other.touched, false, all, other.implied)
        if (other.dead) return Flow(facts, assigned, touched, false, all, implied)
        val common = HashMap<Any, List<Type>>()
        for ((key, types) in facts) {
            val others = other.facts[key] ?: continue
            if (types === others && (Builtins.any in types || types.all { admitsNull(it) })) {
                common[key] = types
                continue
            }
            val kept = types.filter { t -> t in others }.toMutableList()
            if (kept.size < types.size && kept.size < others.size) for (t in shared(types, others)) if (t !in kept) kept.add(t)
            if (Builtins.any !in kept && types.any { !admitsNull(it) } && others.any { !admitsNull(it) }) kept.add(Builtins.any)
            if (kept.isNotEmpty()) common[key] = kept
        }
        val both = if (implied === other.implied) implied else implied.filter { (l, i) -> other.implied[l] == i }
        return Flow(common, if (assigned === other.assigned) assigned else assigned intersect other.assigned, if (touched === other.touched) touched else touched + other.touched, false, all, both)
    }

    /** The start of a function that stands here, which its callers reach. */
    fun alive() = if (dead) Flow(facts, assigned, touched, false, written, implied) else this

    /** The same facts with another record of assignments. */
    fun withAssignments(from: Flow) = Flow(facts, from.assigned, from.touched, dead, from.written, implied)

    /** What this path has assigned, with all that [other] could have written. */
    fun reassigned(other: Flow) = Flow(facts, assigned, touched + other.touched, dead, written + other.written, implied)

    companion object {
        /** Whether the key names one value for as long as it is in sight. */
        fun fixed(key: Any): Boolean = root(key).let { !(it is Local && it.isVar) }
        val START = Flow(emptyMap(), emptySet(), emptySet())
        private fun root(key: Any): Any? = if (key is PropKey) key.base?.let { root(it) } else if (key is Nulled) root(key.of) else key
        private fun dependsOn(key: Any, target: Any): Boolean = key == target || key is Nulled && dependsOn(key.of, target) || key is PropKey && key.base != null && dependsOn(key.base, target)
    }
}

/** Names assigned somewhere in a subtree. */
internal fun assignedNames(ast: Ast, n: Int): Set<String> {
    if (n < 0) return emptySet()
    val names = HashSet<String>()
    for (i in n until ast.next(n)) assignedName(ast, i)?.let(names::add)
    return names
}

/** How many assignments to names a subtree has. */
internal fun assignmentCount(ast: Ast, n: Int): Int = (n until ast.next(n)).count { assignedName(ast, it) != null }

/** The name that this node assigns, if it is an assignment to a name. */
private fun assignedName(ast: Ast, n: Int): String? {
    var target = when (ast.kind(n)) {
        BINARY_EXPRESSION -> ast.first(ast.child(n, OPERATION_REFERENCE)).let { op -> if (op >= 0 && ast.kind(op) in assignments) ast.first(n) else return null }
        PREFIX_EXPRESSION, POSTFIX_EXPRESSION -> ast.first(ast.child(n, OPERATION_REFERENCE)).let { op ->
            if (ast.kind(op) != PLUSPLUS && ast.kind(op) != MINUSMINUS) return null
            if (ast.kind(n) == PREFIX_EXPRESSION) ast.last(n) else ast.first(n)
        }
        else -> return null
    }
    while (ast.kind(target) == PARENTHESIZED || ast.kind(target) == LABELED_EXPRESSION || ast.kind(target) == ANNOTATED_EXPRESSION) target = ast.last(target)
    return if (ast.kind(target) == REFERENCE_EXPRESSION) ast.name(target) else null
}

/** The names that [root] can assign once control has reached [n], in whatever is after it or in a loop around it. */
internal fun assignedAfter(ast: Ast, root: Int, n: Int): Set<String> {
    val names = HashSet<String>()
    for (i in n until ast.next(root)) assignedName(ast, i)?.let(names::add)
    var up = n
    while (up != root) {
        up = ast.parent(up)
        if (ast.kind(up) == FOR || ast.kind(up) == WHILE || ast.kind(up) == DO_WHILE) names.addAll(assignedNames(ast, up))
    }
    return names
}

/**
 * Whether [root] can assign [name] after the closure at [n] is made. In the
 * closure that is only what comes to its end after [here], since each run of
 * it starts with nothing known.
 */
internal fun assignedAfter(ast: Ast, root: Int, n: Int, name: String, here: Int): Boolean {
    for (i in n until ast.next(root)) if (ast.next(i) > here && assignedName(ast, i) == name) return true
    var up = n
    while (up != root) {
        up = ast.parent(up)
        if ((ast.kind(up) == FOR || ast.kind(up) == WHILE || ast.kind(up) == DO_WHILE) && (up until n).any { assignedName(ast, it) == name }) return true
    }
    return false
}

internal val assignments = KindSet(EQ, PLUSEQ, MINUSEQ, MULTEQ, DIVEQ, PERCEQ)
