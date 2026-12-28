package org.jetbrains.kotlin.direct

/** A property read through a stable path. */
data class PropKey(val base: Any?, val prop: PropertySymbol)

/**
 * What is known at one point of a body. [facts] gives extra types of stable
 * values. [assigned] and [touched] are the variables without an initializer
 * that are assigned on every and on some path to this point, and [written]
 * those assigned anywhere before it. A [dead] point is unreachable and joins
 * as the identity.
 */
class Flow(val facts: Map<Any, List<Type>>, val assigned: Set<Any>, val touched: Set<Any>, val dead: Boolean = false, val written: Set<Any> = touched) {
    fun learn(key: Any?, type: Type): Flow {
        if (key == null || dead) return this
        val known = facts[key].orEmpty()
        return if (type in known) this else Flow(facts + (key to known + type), assigned, touched, false, written)
    }

    fun forget(key: Any): Flow {
        val kept = facts.filterKeys { !dependsOn(it, key) }
        return if (kept.size == facts.size) this else Flow(kept, assigned, touched, dead, written)
    }

    fun forgetNames(names: Set<String>): Flow {
        if (names.isEmpty()) return this
        val kept = facts.filterKeys { root(it).let { r -> !(r is Local && r.isVar && r.name in names) } }
        return if (kept.size == facts.size) this else Flow(kept, assigned, touched, dead, written)
    }

    fun forgetVars(): Flow = Flow(facts.filterKeys { root(it).let { r -> !(r is Local && r.isVar) } }, assigned, touched, dead, written)

    /** An assignment that nothing reaches does not count. */
    fun assign(key: Any): Flow = if (dead) this else Flow(facts, assigned + key, touched + key, false, written + key)
    fun end(): Flow = Flow(facts, assigned, touched, true, written)

    fun join(other: Flow): Flow {
        val all = if (written === other.written) written else written + other.written
        if (dead) return if (other.dead) Flow(facts, assigned, touched + other.touched, true, all) else Flow(other.facts, other.assigned, other.touched, false, all)
        if (other.dead) return Flow(facts, assigned, touched, false, all)
        val common = HashMap<Any, List<Type>>()
        for ((key, types) in facts) {
            val others = other.facts[key] ?: continue
            val kept = types.filter { t -> t in others }.toMutableList()
            if (Builtins.any !in kept && types.any { !admitsNull(it) } && others.any { !admitsNull(it) }) kept.add(Builtins.any)
            if (kept.isNotEmpty()) common[key] = kept
        }
        return Flow(common, assigned intersect other.assigned, touched + other.touched, false, all)
    }

    /** The same facts with another record of assignments. */
    fun withAssignments(from: Flow) = Flow(facts, from.assigned, from.touched, dead, from.written)

    companion object {
        val START = Flow(emptyMap(), emptySet(), emptySet())
        private fun root(key: Any): Any? = if (key is PropKey) key.base?.let { root(it) } else key
        private fun dependsOn(key: Any, target: Any): Boolean = key == target || key is PropKey && key.base != null && dependsOn(key.base, target)
    }
}

/** Names assigned somewhere in a subtree, or only inside the closures of it. */
internal fun assignedNames(ast: Ast, n: Int, closuresOnly: Boolean = false): Set<String> {
    if (n < 0) return emptySet()
    val names = HashSet<String>()
    fun visit(i: Int, inside: Boolean) {
        val kind = ast.kind(i)
        if (inside) when (kind) {
            BINARY_EXPRESSION -> {
                val op = ast.first(ast.child(i, OPERATION_REFERENCE))
                if (op >= 0 && ast.kind(op) in assignments) ast.first(i).let { if (ast.kind(it) == REFERENCE_EXPRESSION) names.add(ast.name(it)) }
            }
            PREFIX_EXPRESSION, POSTFIX_EXPRESSION -> {
                val op = ast.first(ast.child(i, OPERATION_REFERENCE))
                if (ast.kind(op) == PLUSPLUS || ast.kind(op) == MINUSMINUS) ast.each(i) { if (ast.kind(it) == REFERENCE_EXPRESSION) names.add(ast.name(it)) }
            }
        }
        val closure = kind == FUNCTION_LITERAL || kind == FUNCTION || kind == CLASS_BODY
        ast.each(i) { visit(it, inside || closure) }
    }
    visit(n, !closuresOnly)
    return names
}

internal val assignments = setOf(EQ, PLUSEQ, MINUSEQ, MULTEQ, DIVEQ, PERCEQ)
