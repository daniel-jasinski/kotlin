// WITH_STDLIB
// MODULE: lib
// FILE: lib.kt
package lib

@JvmInline value class Count(val number: Long)
@JvmInline value class Name(val text: String?) { override fun toString() = "name $text" }

// MODULE: main(lib)
// FILE: main.kt
import kotlin.time.Duration.Companion.seconds
import lib.*

class Retry(val delay: kotlin.time.Duration, val count: Count) {
    override fun hashCode(): Int {
        var result = 1.5.hashCode()
        result = 31 * result + delay.hashCode()
        result = 31 * result + count.hashCode()
        return result
    }
}

fun box(): String {
    val delay = 1.seconds
    if (31 + delay.hashCode() != 31 + (delay as Any).hashCode()) return "hash of a duration"
    if (Count(3).hashCode() + 1 != 3L.hashCode() + 1) return "hash"
    if (Count(3).toString() != "Count(number=3)" || Name(null).toString() != "name null") return "text: ${Count(3)} ${Name(null)}"
    if (!Count(3).equals(Count(3)) || Count(3).equals(3L) || Name("a").equals(null)) return "equality"
    val hash = Count(4)::hashCode
    if (hash() != 4L.hashCode()) return "reference"
    if (Retry(delay, Count(1)).hashCode() != Retry(delay, Count(1)).hashCode()) return "in a class"
    return "OK"
}
