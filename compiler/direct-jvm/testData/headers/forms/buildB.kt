package forms.buildB
fun f(p: String): List<String> { val n = buildList { add(p); addAll(p.split(".").drop(1)) }; return n }
