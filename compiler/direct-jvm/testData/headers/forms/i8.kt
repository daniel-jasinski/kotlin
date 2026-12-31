package forms.i8
fun interface MF { fun a(h: Int): Int }
class A { val m: MF = { it }; var n: MF = { 1 }; lateinit var o: MF; val p: MF get() = { it }; init { o = { 3 } }; val q: MF by lazy { MF { 1 } } }
