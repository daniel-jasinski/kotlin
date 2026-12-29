// K2: smart cast to 'String' is impossible, because 'c' is a local variable that is mutated in a capturing closure.
fun f(x: String?) { var c = x; c = "a"; fun g() { c = null }; g(); c.length }
