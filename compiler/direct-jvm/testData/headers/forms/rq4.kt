package forms.rq4
class Ast
fun opts(a: Ast) = true
fun h(f: F) = f.opts
class F(val ast: Ast) { val opts by lazy { opts(ast) } }
