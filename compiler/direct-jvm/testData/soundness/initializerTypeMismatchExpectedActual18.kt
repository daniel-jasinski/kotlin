// K2: initializer type mismatch: expected 'Int', actual 'String'.
import kotlin.experimental.ExperimentalTypeInference
@OptIn(ExperimentalTypeInference::class) @OverloadResolutionByLambdaReturnType fun g(f: () -> Int) = 1
@JvmName("g2") fun g(f: () -> String) = ""
fun h() { val a: Int = g { 1 }; val b: String = g { "" }; val c: Int = g { "" } }
