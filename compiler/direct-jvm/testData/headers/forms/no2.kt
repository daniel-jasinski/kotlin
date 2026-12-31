package forms.no2
open class C { open external fun a(x: Int = 1, y: String = "a"): Int; @JvmOverloads external fun z(x: Int = 1); @Throws(Exception::class) external fun t(); @Synchronized external fun s() }
class D : C() { override external fun a(x: Int, y: String): Int; external override fun toString(): String }
external fun String.x(y: List<String>): Map<String, Int>
external operator fun String.get(y: List<String>): Map<String, Int>
external fun <T : Any> tt(t: T): T?
