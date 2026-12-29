// K2: smart cast to 'String' is impossible, because 'c' is a local variable that is mutated in a capturing closure.
fun f(x: String?) { var c = x; if (c == null) return; val o = object : Runnable { override fun run() { c.length; c = null } } }
