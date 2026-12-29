// K2: return type mismatch: expected 'kotlin.collections.List<Int>', actual 'java.util.List<Int>'.
import java.util.List
fun f(x: List<Int>): kotlin.collections.List<Int> = x
