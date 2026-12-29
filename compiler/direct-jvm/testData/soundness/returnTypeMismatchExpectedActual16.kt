// K2: return type mismatch: expected 'java.lang.annotation.Retention', actual 'kotlin.annotation.Retention'.
import java.lang.annotation.*
fun f(x: Retention): java.lang.annotation.Retention = x
