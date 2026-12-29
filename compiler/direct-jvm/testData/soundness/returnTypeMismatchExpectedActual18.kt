// K2: return type mismatch: expected 'kotlin.String', actual 'java.lang.String'.
import java.lang.*
fun f(): kotlin.String = String(charArrayOf('a'))
