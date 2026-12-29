// FILE: a1.kt
package a1

interface Sy; interface OD<S : Sy> { val s: S; val fo: Boolean }
fun <S : Sy, T : OD<S>> res(t: T) {}
fun g(o: OD<*>) { res(o) }

// FILE: a2.kt
package a2

interface Sy; interface OD<S : Sy> { val s: S; val fo: Boolean }
fun <S : Sy, T : OD<S>> res(t: T): T = t
fun g(o: OD<out Sy>): OD<*> = res(o)

// FILE: a7.kt
package a7

fun f(b: Boolean): List<() -> Any> = listOfNotNull({ 3 }, if (b) { { 3 } } else null)

// FILE: a8.kt
package a8

fun f(b: Boolean): List<() -> Any> = listOf({ 3 }, { "a" })

// FILE: a9.kt
package a9

fun f(b: Boolean): List<() -> Any> = listOfNotNull({ 3 }, { "a" })

// FILE: b1.kt
package b1

class Od(var c: List<String?>) { fun e(): String { var b = c.get(0); if (b != null) { return b }; b = String(); c = listOf(b); return b } }

// FILE: b2.kt
package b2

import java.lang.ref.SoftReference
class Od(var c: SoftReference<String?>) { fun e(): String { var b = c.get(); if (b != null) { return b }; b = String();  return b } }

// FILE: b3.kt
package b3

class Od(var c: List<String?>) { fun e(): String { var b = c.get(0);  b = "";  return b } }

// FILE: b4.kt
package b4

import java.nio.ByteBuffer
class Od(var c: List<ByteBuffer?>) { fun e(): ByteBuffer { var b = c.get(0);  b = ByteBuffer.wrap(ByteArray(3));  return b } }

// FILE: box.kt
fun box(): String {
    return "OK"
}
