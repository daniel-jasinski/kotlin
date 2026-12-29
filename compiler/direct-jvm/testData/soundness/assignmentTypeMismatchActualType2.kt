// K2: assignment type mismatch: actual type is 'String', but 'Int' was expected.
class C { var m = 1 }
fun f(c: C?): Int { c?.m = "a"; return 1 }
