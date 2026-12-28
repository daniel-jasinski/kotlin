/** Resolve an annotated tie only when every applicable candidate provides
 * the same lambda input types. Analyzing a body per candidate would leak
 * speculative bindings and duplicate work for nested lambdas. */
internal fun BodyChecker.resolveLambdaOverload(
    scope: Scope,
    choices: List<Candidate>,
    args: List<Arg>,
    expected: Ty,
    types: List<Ty>,
): Solution? {
    if (choices.size < 2 || args.size != 1 || types.isNotEmpty()) return null
    val arg = args.single()
    if (!arg.lambda || t.kind[arg.node] != "LAMBDA_EXPRESSION") return null
    val library = index.binaries ?: return null
    if (choices.none { it.d.jvm?.let(library::byLambdaReturn) == true }) return null
    val alternatives = choices.mapNotNull { inf.solve(listOf(it), args, unknown, types) }
    if (alternatives.size < 2) return null
    var shape: Ty? = null
    for (alternative in alternatives) {
        val parameter = alternative.target.params.singleOrNull() ?: return null
        val type = parameter.type.sub(alternative.vars)
        if (!type.lambda || type.receiverFunction || type.suspending || type.nullable) return null
        val inputs = type.args.dropLast(1)
        if (inputs.any { it.invalid || !it.closedOver(variables) }) return null
        val signature = function(inputs, unknown)
        if (shape != null && shape != signature) return null
        shape = signature
    }
    val result = lambda(scope, arg.node, shape ?: return null)
    t.inferred[arg.node] = result
    if (!result.lambda || result.invalid) return null
    arg.ty = result
    val chosen = alternatives.singleOrNull { candidate ->
        val formal = candidate.target.params.single().type
        inf.constrain(formal, result, candidate) && inf.complete(candidate)
    } ?: return null
    return inf.solve(listOf(chosen.choice), args, expected, types)
}
