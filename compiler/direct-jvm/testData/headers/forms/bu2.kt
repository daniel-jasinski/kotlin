package forms.bu2
fun a(b: Boolean, f: Pair<String, String>): Boolean { val p = if (b) listOf("").map { it to it }.flatMap { (a, b) -> a.split(".") + b } else { buildList { add(f.first)
  addAll(f.second.split(".").reversed().scan("") { acc, name -> if (acc.isEmpty()) name else "$name.$acc" }.drop(1)) } }
return p.any { it in "" } }
