package forms.bu1
fun a(b: Boolean, f: Pair<String, String>) = if (b) listOf("") else buildList { add(f.first)
  addAll(f.second.split(".").reversed().scan("") { acc, name -> if (acc.isEmpty()) name else "$name.$acc" }.drop(1)) }
