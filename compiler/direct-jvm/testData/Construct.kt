package sample.calc
fun describe(n: Int, text: String): Reading = Reading(n, text, true)
fun read(r: Reading): Int = r.count
fun nameOf(r: Reading): String = r.label
fun ready(r: Reading): Boolean = r.isReady
fun Reading(n: Int): Int = n
fun nullableLabel(text: String?): String? = text
fun <Unused> uncheckedTag(n: Int): Int = n
