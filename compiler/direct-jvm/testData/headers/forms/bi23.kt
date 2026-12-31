package forms.bi23
fun a(b: List<String>?) { val x = b ?: buildList { add("") }; println(x) }
