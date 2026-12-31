package forms.pd5
fun a(x: Int) = 1
fun f(b: Int = a(1), a: () -> Int = { 1 }) = b
