// WITH_STDLIB
// K2 computes every part of a sum of strings before it turns the first into text, also through nested templates and calls of toString.
class Count(var n: Int) {
    override fun toString() = "$n"
    fun next(): Count { n++; return this }
}
@JvmInline value class Held(val c: Count)

fun many(c: Count) = "" + c.next() + c.next() + c.next() + c.next() + c.next() + c.next() + c.next() + c.next()
const val PART = "0123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789"
const val MORE = PART + PART + PART + PART + PART + PART + PART + PART + PART + PART
const val HUGE = MORE + MORE + MORE + MORE + MORE + MORE + MORE + MORE + MORE + MORE + MORE + MORE

fun box(): String {
    val c = Count(1)
    val s = StringBuilder()
    val results = listOf(
        "a" + s + s.append("x") + s.append("y"), "" + c + c.next(), "$c${c.next()}", "${"$c" + c.next()}" + c.next(),
        c.toString() + c.next().toString(), many(c), "" + Held(c) + c.next(), "\u0001" + c + "\u0002",
    )
    val long = HUGE + c + HUGE + HUGE + HUGE + HUGE + HUGE + HUGE
    val expected = listOf("axyxyxy", "22", "33", "555", "66", "1414141414141414", "Held(c=14)15", "\u000115\u0002")
    return if (results == expected && long.length == 84002 && long.endsWith("89")) "OK" else "$results ${long.length}"
}
