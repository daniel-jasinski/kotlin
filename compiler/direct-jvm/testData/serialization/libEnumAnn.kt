// MODULE: lib
// FILE: lib.kt
package l


enum class E { @Deprecated("x") ONE, TWO }

// MODULE: main(lib)
// FILE: main.kt
import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*
import l.*

@Serializable class U(val p: E, val q: java.time.DayOfWeek)

fun box(): String = listOf(
    roundTrip(U.serializer(), U(E.TWO, java.time.DayOfWeek.MONDAY)),
).joinToString()
