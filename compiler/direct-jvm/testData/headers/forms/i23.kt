package forms.i23
fun interface MF : (Int) -> Int
val m: MF = { it }
fun f(): MF = { it + 1 }
