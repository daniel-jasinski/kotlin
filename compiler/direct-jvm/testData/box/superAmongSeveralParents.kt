// The one parent that has code for the member is the one that super means.
interface I { fun m(): Int = 1; val p: Int get() = 5 }
interface J { fun m(): Int; val p: Int }
class K : I, J {
    override fun m() = super.m() + 1
    override val p get() = super.p + 1
}

abstract class Shape { abstract fun area(): Int }
interface Unit1 { fun area(): Int = 1 }
class Square : Shape(), Unit1 { override fun area() = super<Unit1>.area() + 3 }

interface Named { override fun toString(): String }
open class Base { override fun toString() = "base" }
class Both : Base(), Named { override fun toString() = super.toString() + "!" }

fun box(): String {
    val all = "${K().m()} ${K().p} ${Square().area()} ${Both()}"
    return if (all == "2 6 4 base!") "OK" else all
}
