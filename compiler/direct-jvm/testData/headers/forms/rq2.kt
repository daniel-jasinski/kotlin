package forms.rq2
class Ast
fun opts(a: Ast): Boolean = true
class F(val ast: Ast) { val opts by lazy(LazyThreadSafetyMode.NONE) { opts(ast) } }
