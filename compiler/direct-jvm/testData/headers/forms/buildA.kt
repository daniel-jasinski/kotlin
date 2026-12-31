package forms.buildA
fun f(p: Pair<String, String>?) : Boolean { val n = if (p == null) listOf("a").map { it } else { buildList { add(p.first + "." + p.second); addAll(p.second.split(".").reversed().scan("") { a, b -> a + b }.drop(1)) } }
 return n.any { it == "" } }
