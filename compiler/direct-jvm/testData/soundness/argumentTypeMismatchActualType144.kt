// K2: argument type mismatch: actual type is 'Function<Nothing>', but 'MF' was expected.
fun interface MF { fun a(h: Int): Int }
fun f(l: MutableList<MF>, a: Array<MF>, m: MutableMap<Int, MF>) { a[0] = { it }; l[0] = { it + 1 }; m[1] = { it + 2 }; l += { x: Int -> x } }
