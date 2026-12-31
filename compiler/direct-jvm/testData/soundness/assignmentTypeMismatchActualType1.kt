// K2: assignment type mismatch: actual type is 'KFunction1<Int, Int>', but 'MF' was expected.
fun interface MF { fun a(h: Int): Int }
fun f(b: Boolean) { val x: MF; x = Int::inc }
