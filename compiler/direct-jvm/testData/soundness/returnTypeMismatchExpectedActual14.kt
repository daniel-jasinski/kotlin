// K2: return type mismatch: expected 'java.util.List<Int>', actual 'kotlin.collections.List<Int>'.
import java.util.*
fun f(x: List<Int>): java.util.List<Int> = x
