// K2: return type mismatch: expected 'kotlin.collections.Map.Entry<Int, Int>', actual 'java.util.Map.Entry<Int, Int>'.
import java.util.Map.*
fun f(x: Entry<Int, Int>): kotlin.collections.Map.Entry<Int, Int> = x
