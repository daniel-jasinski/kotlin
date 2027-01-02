// WITH_STDLIB
// MODULE: lib
// FILE: lib.kt
package lib

@Retention(AnnotationRetention.RUNTIME)
annotation class From(val low: Double = 1.0, val open: Boolean = false)

interface Scope {
    fun String.weight(@From(low = 2.0) weight: Float, fill: Boolean = true): String
    fun plain(a: Int, @From b: Int): Int
    var width: Int
        get() = 1
        set(@From(open = true) value) {}
}

object Real : Scope {
    override fun String.weight(weight: Float, fill: Boolean) = "$this $weight $fill"
    override fun plain(a: Int, b: Int) = a + b
}

// MODULE: main(lib)
// FILE: main.kt
import lib.*

class Mine(real: Scope) : Scope by real

fun box(): String {
    val mine = Mine(Real)
    val used = with(mine) { "a".weight(2f) } + mine.plain(1, 2)
    val notes = Mine::class.java.declaredMethods.sortedBy { it.name }.map { m -> m.name + m.parameterAnnotations.map { it.toList() } }
    val expected = "a 2.0 true3[getWidth[], plain[[], [@lib.From(low=1.0, open=false)]], setWidth[[@lib.From(low=1.0, open=true)]], weight[[], [@lib.From(low=2.0, open=false)], []]]"
    return if (used + notes == expected) "OK" else used + notes
}
