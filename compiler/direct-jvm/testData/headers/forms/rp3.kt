package forms.rp3
class Ast
fun opts(a: Ast) = true
class F(val ast: Ast) { val opts get() = opts(ast) }
