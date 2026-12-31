// K2: 'break' or 'continue' crosses a function or class boundary.
fun f(l: List<Int>) { for (i in l) { fun g() { break } } }
