// K2: cannot check for instance of erased type 'KFunction1<Int, Int>'.
fun f(x: Any) = x is kotlin.reflect.KFunction1<Int, Int>
