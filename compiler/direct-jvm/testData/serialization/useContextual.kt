@file:UseContextualSerialization(Date::class)

import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import java.util.Date
import support.*

@Serializable class A(val s: Date, val t: List<Date?>)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(Date(1), listOf())),
).joinToString()
