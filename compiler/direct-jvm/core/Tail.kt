package org.jetbrains.kotlin.direct

/**
 * Marks the calls that a `tailrec` function makes to itself as its last action.
 * They become jumps to its start. The rules are those of K2, so that a program
 * needs no more stack here than there.
 */
internal class TailCalls(private val f: FunctionSymbol) {
    private val frame = f.frame!!
    private val unit = isUnit(settled(frame.result ?: Builtins.unit))
    private var fromLambda = false

    fun mark() {
        frame.body?.let { walk(it, true, false) }
        // K2 shares its parameters with the closures of such a function, which then see the values of later calls.
        if (fromLambda && frame.body.let { it != null && closes(it) }) decline("tail call from a lambda beside a closure")
    }

    private fun walk(expr: Expr, last: Boolean, inLambda: Boolean) {
        when (val e = expr.real) {
            is Return -> e.value?.let { walk(it, e.target === frame, inLambda) }
            is Block -> for ((i, s) in e.body.withIndex()) {
                val end = if (i == e.body.lastIndex) last else unit && returns(e.body[i + 1])
                walk(s, end, inLambda)
                if (settled(s.type).isClass("kotlin/Nothing")) break
            }
            is If -> { walk(e.condition, false, inLambda); walk(e.then, last, inLambda); e.otherwise?.let { walk(it, last, inLambda) } }
            is Logic -> { walk(e.left, false, inLambda); walk(e.right, last, inLambda) }
            is Discard -> walk(e.value, last, inLambda)
            is Try -> Unit
            is LambdaExpr -> if (e.frame.inlined) e.frame.body?.let { walk(it, false, true) }
            else -> {
                e.children { walk(it, false, inLambda) }
                if (e is Call && last && e.fn === f && !e.viaSuper && sameInstance(e.dispatch) && !(f.isOverride && e.args.any { it == null })) {
                    e.tail = frame
                    if (inLambda) fromLambda = true
                }
            }
        }
    }

    private fun returns(e: Expr): Boolean =
        if (e is Discard) returns(e.value) else e is Return && e.target === frame && e.value.let { it == null || it is Const && isUnit(it.type) || it is ObjectRef && isUnit(it.type) }

    private fun sameInstance(e: Expr?) = e == null || f.owner!!.isObject || e is ThisRef && e.owner === f.owner
}

/** Whether there is code in an expression that keeps variables for later. */
internal fun closes(expr: Expr): Boolean {
    val e = expr.real
    if (e is DeclareClass || e is DeclareFunction || e is New && (e.ctor.owner as? SourceClass)?.anonymous == true) return true
    if (e is LambdaExpr) return !e.frame.inlined || e.frame.body?.let { closes(it) } == true
    var found = false
    e.children { if (closes(it)) found = true }
    return found
}
