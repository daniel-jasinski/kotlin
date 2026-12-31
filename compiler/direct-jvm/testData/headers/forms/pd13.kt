package forms.pd13
fun a() = 1
fun f(b: () -> Int = { a() }, a: Int = 1) = b
