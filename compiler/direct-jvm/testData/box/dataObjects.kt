// WITH_STDLIB
package some.place

sealed interface State
data object Idle : State
data object Busy : State { val n = 1 }
class Outer { data object Inner { override fun toString() = "own" } }

abstract class Base { override fun toString() = "base" }
data object Child : Base()

data class Hidden private constructor(val x: Int) { companion object { fun of(x: Int) = Hidden(x) } }

@ConsistentCopyVisibility
data class Closed private constructor(val x: Int) {
    fun next() = copy(x = x + 1)
    companion object { fun of(x: Int) = Closed(x) }
}

@ConsistentCopyVisibility
data class Module internal constructor(val x: Int, val y: String)

fun box(): String {
    check("$Idle $Busy" == "Idle Busy" && Outer.Inner.toString() == "own" && Child.toString() == "Child")
    check(Idle.hashCode() == "some.place.Idle".hashCode())
    check(Outer.Inner.hashCode() == "some.place.Outer.Inner".hashCode())
    val s: State = Busy
    check(s == Busy && s != Idle && setOf(Idle, Busy, s).size == 2)
    check(Hidden.of(1).copy(2).x == 2)
    check(Closed.of(1).next() == Closed.of(2))
    check(Module(1, "a").copy(y = "b") == Module(1, "b"))
    return "OK"
}
