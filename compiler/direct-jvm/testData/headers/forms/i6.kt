package forms.i6
fun interface S { suspend fun a(x: Int): Int }
val s: S = { it }
