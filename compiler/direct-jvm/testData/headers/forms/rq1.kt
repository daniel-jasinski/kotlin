package forms.rq1
class Ast
fun opts(a: Ast) = true
class F(val ast: Ast) { val opts by lazy(LazyThreadSafetyMode.NONE) { opts(ast) } }
