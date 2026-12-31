package forms.bu4
fun a(b: Boolean) { val x = if (b) listOf("") else { buildList { addAll(listOf("").scan("") { a, n -> a + n }) } } }
