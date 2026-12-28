// Parameters are immutable. Derive only necessary arity constraints, leaving
// named arguments, ambiguity and the final ranking to the regular solver.
class OverloadShape(params: List<Parameter>) {
    val spread = params.lastOrNull()?.many == true
    val minimum = params.count { !it.many && !it.optional }
    val maximum = if (spread) Int.MAX_VALUE else params.size
    val invalidType = params.any { it.type.invalid }
    val unsupported = params.size > 62 || params.any { it.many && it !== params.last() }
    fun accepts(count: Int) = count in minimum..maximum && !invalidType && !unsupported
}
