// MODULE: lib
// FILE: lib.kt
package l


open class X { var a = 4 }
abstract class Y(var z: Int = 3)

// MODULE: main(lib)
// FILE: main.kt
import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*
import l.*

@Serializable class U(val p: Int) : X()
@Serializable class V(val p: Int) : Y()

fun box(): String = listOf(
    roundTrip(U.serializer(), U(1)),
    roundTrip(V.serializer(), V(1)),
).joinToString()
