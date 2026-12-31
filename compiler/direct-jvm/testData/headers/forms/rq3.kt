package forms.rq3
class Ast
fun opts(a: Ast) = true
class F(val ast: Ast) { val opts by lazy { opts(ast) }; fun g() = opts }
