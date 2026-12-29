// WITH_STDLIB
@RequiresOptIn annotation class Marked

class Plain { var x: Int = 1
    @Deprecated("", level = DeprecationLevel.ERROR) set }
class Setters {
    @set:Marked var x: Int = 1
    var y = 2
        @Marked set
}
class Getter { @get:Deprecated("", level = DeprecationLevel.ERROR) var x: Int = 1 }
enum class E { A, @Deprecated("", level = DeprecationLevel.ERROR) B }
class P(val x: Int) { @Deprecated("", level = DeprecationLevel.ERROR) constructor() : this(1) }

interface O<S> { val given: Boolean; fun one(): Int = 1 }
class Given : O<Int> { override val given = true }

@OptIn(Marked::class)
fun change(s: Setters) { s.x = 4; s.y++ }

fun box(): String {
    val s = Setters()
    val before = s.x + s.y
    change(s)
    Getter().x = 5
    val given = listOf(Given()).map(O<*>::given)
    val all = "$before ${s.x + s.y} ${Plain().x} ${E.A} ${E.values().size} ${P(2).x} $given ${(O<*>::one)(Given())}"
    return if (all == "3 7 1 A 2 2 [true] 1") "OK" else all
}
