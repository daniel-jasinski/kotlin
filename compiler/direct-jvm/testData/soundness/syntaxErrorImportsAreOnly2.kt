// K2: syntax error: imports are only allowed in the beginning of file.
// FILE: a.kt
package p
class List<T>
// FILE: b.kt
import p.*
import java.util.*
fun f(x: List<Int>): p.List<Int> = x
