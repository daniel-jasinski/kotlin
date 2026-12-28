package sample.dependency

@JvmName("hasAny")
fun matches(value: String, first: String, second: String, folded: Boolean = true): Boolean =
    value.equals(first, folded) || value.equals(second, folded)

@JvmInline value class Key(val text: String)
class Window(val key: Key?, val range: Range?)
class Range(val key: Key, val minimum: Long)

private val trace = StringBuilder()
fun tick(value: Int): Int {
    trace.append(value)
    return value
}
fun traceAndClear(): String = trace.toString().also { trace.setLength(0) }
