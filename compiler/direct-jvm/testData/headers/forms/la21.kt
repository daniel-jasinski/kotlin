package forms.la21
fun f(b: Boolean) { val c = if (b) { { x: StringBuilder -> x.setLength(1); x.append("") } } else { { x -> x.setLength(1) } }; c(StringBuilder()) }
