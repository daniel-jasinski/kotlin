// MODULE: lib
// FILE: lib.kt
package l

import kotlinx.serialization.*

@Serializable open class X { val a = 4 }
@Serializable open class Y(val b: Int) : X()

// MODULE: main(lib)
// FILE: main.kt
import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*
import l.*

@Serializable class U(val p: Int) : Y(3)

fun box(): String = listOf(
    roundTrip(U.serializer(), U(1)),
).joinToString()
