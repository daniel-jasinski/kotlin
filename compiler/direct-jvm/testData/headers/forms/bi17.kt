package forms.bi17
fun a(b: Boolean) = if (b) listOf("") else buildList { add("x"); for (i in 0..2) add(get(0).uppercase()) }
