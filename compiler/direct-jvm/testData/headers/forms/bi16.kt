package forms.bi16
fun a(b: Boolean) = (if (b) listOf("") else buildList { add(size.toString()); addAll(this) }).map { it.length }
