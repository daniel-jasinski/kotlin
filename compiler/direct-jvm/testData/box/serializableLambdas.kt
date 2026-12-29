// The JVM can write a lambda for a serializable interface, and the class of the lambda reads it again.

// FILE: Step.java
import java.io.Serializable;

public interface Step<A, B> extends Serializable { B take(A a); }

// FILE: main.kt
import java.io.*

class Scale(val by: Int) : Serializable {
    fun step(more: Long, text: String?): Step<Int, String> = Step { "${it * by + more}$text" }
}

fun half(n: Int): Int = n / 2

fun <T : Any> copy(t: T): T {
    val bytes = ByteArrayOutputStream()
    ObjectOutputStream(bytes).use { it.writeObject(t) }
    return ObjectInputStream(ByteArrayInputStream(bytes.toByteArray())).use { it.readObject() } as T
}

fun box(): String {
    val a = copy(Scale(3).step(1L, null)).take(5)
    if (a != "16null") return "captured $a"
    if (copy(Step<Int, Int> { it + 1 }).take(1) != 2) return "plain"
    val f: (Int) -> Int = ::half
    if (Step(f).take(8) != 4) return "wrapped"
    return "OK"
}
