package forms.rp2
class Ast
fun opts(a: Ast) = true
class F(val ast: Ast) { val opts = opts(ast) }
