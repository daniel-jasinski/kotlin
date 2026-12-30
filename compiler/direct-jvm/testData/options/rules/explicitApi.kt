// OPTIONS: -Xexplicit-api=strict
// ACCEPTED: everything says it
public fun f(): Int = 1
public class A public constructor(public val x: Int) {
    public fun g() {}
    override fun toString(): String = ""
    private fun h() = 1
    internal val z = 2
    public var w: Int = 1; private set
    public val String.length2: Int get() = length
}
public interface I { public fun x(); public var z: Int; public companion object { public const val C: Int = 1 } }
public typealias Alias = Int
// ACCEPTED: exempt from it
public data class A(val x: Int) { val y: Int = 1 }
public annotation class B(val x: Int)
public enum class E { X, Y { fun q() = 1 }; public open fun z() {} }
internal class C { fun f() = 1; val x = 2; class D { fun z() = 1 } }
private class P { fun f() = 1 }
@PublishedApi internal fun published(): Int = 1
@PublishedApi internal class Q { fun x() = 1 }
public fun g(): Int {
    class L { fun z() = 1; val q = 2 }
    fun k() = 1
    return k() + L().z() + object { val v = 1 }.v
}
// REFUSED: function without a visibility
fun f(): Int = 1
// REFUSED: function without a type
public fun f() = 1
// REFUSED: property without a type
public val x = 1
// REFUSED: property of a constructor
public class A(val x: Int)
// REFUSED: class
class A
// REFUSED: nested class
public class A { class B }
// REFUSED: companion
public class A { companion object { } }
// REFUSED: secondary constructor
public class A { constructor(x: Int) }
// REFUSED: alias
typealias X = Int
// REFUSED: override without a type
public class A { override fun toString() = "" }
// REFUSED: data class property without a type
public data class A(public val x: Int) { val y = 1 }
// REFUSED: protected delegate
public open class S { protected val z by lazy { 1 } }
// REFUSED: published function without a type
@PublishedApi internal fun x() = 1
// REFUSED: interface member
public interface I { fun x() }
