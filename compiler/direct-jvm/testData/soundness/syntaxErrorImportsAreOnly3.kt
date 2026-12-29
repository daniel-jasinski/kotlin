// K2: syntax error: imports are only allowed in the beginning of file.
// FILE: a.kt
package p
class Date
// FILE: b.kt
import p.*
import java.util.*
fun f(x: Date): p.Date = x
