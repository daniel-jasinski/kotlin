// MODULE: lib
// FILE: lib.kt
package l

import kotlinx.serialization.*

@Serializable open class X(val a: Int = 4, @SerialName("bb") val b: String) { var c: Double = 4.0; @Transient var t = 4; private var hidden = "h"; val g get() = a; @Required var r = 3 }
@Serializable abstract class Ab<T>(val t: T) { abstract val z: T; var o: List<T>? = null }

// MODULE: main(lib)
// FILE: main.kt
import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*
import l.*

@Serializable class U(val p: Int) : X(3, "q")
@Serializable open class W<Z>(override val z: Z, val y: Int = 5) : Ab<Z>(z)
@Serializable class WW : W<String>("r")

fun box(): String = listOf(
    roundTrip(U.serializer(), U(1)),
    roundTrip(W.serializer(Int.serializer()), W(1).also { it.o = listOf(3) }),
    roundTrip(WW.serializer(), WW()),
).joinToString()
