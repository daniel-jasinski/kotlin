package forms.la1
fun f(b: Boolean, n: MutableList<Int>?) { val c = if (b) { { x: MutableList<Int> -> x.add(1); x.add(2) } } else { { x -> x.add(1) } }; n?.let(c) }
