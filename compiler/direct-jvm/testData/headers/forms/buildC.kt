package forms.buildC
fun f(p: String) = buildList { addAll(p.split(".").drop(1)) }
