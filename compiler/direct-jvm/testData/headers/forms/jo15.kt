package forms.jo15
class Q { fun a() = 1 }; class R { fun b() = 1 }
fun h(a: (Q) -> Int, b: (R) -> Int, c: Boolean) = if (c) a else b
fun i(a: (Q) -> Int, b: (R) -> Int, c: Boolean) { val x = if (c) a else b; println(x) }
fun j(a: (Q) -> Int, b: (Any) -> Int, c: Boolean) = (if (c) a else b)(Q())
