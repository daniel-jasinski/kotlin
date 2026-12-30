// FILE: b3.kt
package b3

interface A { suspend fun foo(a: Int) }
interface B { suspend fun foo(a: Int) }
interface C : A, B

// FILE: b4.kt
package b4

interface A { suspend fun foo(a: Int) }
interface B { suspend fun foo(b: Int) }
abstract class C : A, B

// FILE: b6.kt
package b6

interface A { suspend fun foo(a: Int) }
interface B { fun foo(a: String) }
interface C : A, B

// FILE: box.kt
fun box(): String {
    return "OK"
}
