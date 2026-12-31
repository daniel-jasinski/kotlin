package forms.buildD
fun f(p: String) = buildList { add(p); addAll(p.split(".").scan("") { a, b -> if (a.isEmpty()) b else "$b.$a" }.drop(1)) }
