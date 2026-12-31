package forms.nl1
fun f(g: ((String) -> Int)?) = g ?: { a: Int -> 1 }
