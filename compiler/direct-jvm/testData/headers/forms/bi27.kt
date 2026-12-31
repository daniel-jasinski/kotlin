package forms.bi27
fun a(b: Boolean, n: List<String?>) = if (b) n else buildList { add(null); add("") }
