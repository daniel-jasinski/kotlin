// K2: smart cast to 'String' is impossible, because 's' is a local variable that is mutated in a capturing closure.
fun f(c: String?) { if (c != null) { var s = c; val g = { s.length }; s = "b" } }
