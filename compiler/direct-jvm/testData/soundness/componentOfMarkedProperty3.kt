// K2: this declaration needs opt-in. Its usage must be marked with '@om.Mk' or '@OptIn(om.Mk::class)'
// MODULE: lib
// FILE: lib.kt
package om
@RequiresOptIn annotation class Mk
data class D(@property:Mk val x: Int, val y: Int)
// MODULE: main(lib)
// FILE: main.kt
import om.*
fun f(d: D): Int { val (_, y) = d; return y }
