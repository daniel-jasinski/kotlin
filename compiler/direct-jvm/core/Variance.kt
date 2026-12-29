package org.jetbrains.kotlin.direct

/** Whether the class or one around it declares an `in` or `out` parameter. */
internal fun variant(c: ClassSymbol): Boolean =
    c.params.any { it.variance != Variance.INV } || c.outer?.let { variant(it) } == true || (c as? SourceClass)?.home?.owner?.let { variant(it) } == true

/** Whether a type has declared `in` and `out` parameters only in positions that allow them. */
internal fun stands(t: Type, position: Variance): Boolean = when (t) {
    is ParamType -> t.param.variance == Variance.INV || t.param.variance == position
    is ClassType -> t.args.withIndex().all { (i, a) ->
        val use = if (a.variance == Variance.INV) t.symbol.params[i].variance else a.variance
        a.variance == Variance.STAR || stands(a.type, when (use) {
            Variance.OUT -> position
            Variance.IN -> if (position == Variance.OUT) Variance.IN else if (position == Variance.IN) Variance.OUT else Variance.INV
            else -> Variance.INV
        })
    }
    else -> true
}

/** Whether the signature of a member has the parameters of its class only in positions that allow them. What has `@UnsafeVariance` is [exempt] from the rules. */
internal fun Module.stands(s: CallableSymbol, exempt: Boolean = true): Boolean {
    fun checked(file: SourceFile?, n: Int, scope: Scope?): Type? = if (exempt) unexempt(file, n, scope) else null
    for (p in s.typeParams) for (b in p.bounds) if (!stands(b, Variance.IN)) return false
    if (s.receiver?.let { stands(it, Variance.IN) } == false) return false
    return when (s) {
        is FunctionSymbol -> s.params.all { stands(checked(s.file, it.node, s.scope) ?: it.type, Variance.IN) } && stands(checked(s.file, s.node, s.scope) ?: s.result, Variance.OUT)
        is PropertySymbol -> s.contextParams.all { stands(it.type, Variance.IN) } && stands(checked(s.file, s.node, s.scope) ?: s.type, if (s.isVar) Variance.INV else Variance.OUT)
    }
}

/** The declared type of a declaration as far as the variance rules look at it, or null if that is all of it. */
private fun Module.unexempt(file: SourceFile?, n: Int, scope: Scope?): Type? {
    if (file == null || n < 0 || scope == null) return null
    val ast = file.ast
    val name = ast.child(n, IDENTIFIER)
    var type = -1
    ast.each(n) { if (ast.kind(it) == TYPE_REFERENCE && it > name) type = it }
    if (type < 0 || (type until ast.next(type)).none { ast.kind(it) == ANNOTATION_ENTRY && annotationName(ast, it) == "UnsafeVariance" }) return null
    unchecked = true
    return typeOf(file, type, scope).also { unchecked = false }
}

/** A private member that breaks the variance rules belongs to its instance: only `this` can use it. */
internal fun Module.ownOnly(s: CallableSymbol): Boolean {
    if (s.visibility != Visibility.PRIVATE || s.origin != Origin.SOURCE || s.isStatic) return false
    val c = s.owner ?: return false
    return s.ownOnly ?: (variant(c) && !(s is FunctionSymbol && s.isConstructor) && !stands(s, false)).also { s.ownOnly = it }
}
