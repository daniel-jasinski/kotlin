// K2: smart cast to 'String' is impossible, because 'c' is a local variable that is mutated in a capturing closure.
fun f(x: String?) { var c = x; if (c != null) { c.length; val g = { c = null }; c.length; g(); c.length } }
