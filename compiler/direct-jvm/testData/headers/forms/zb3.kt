package forms.zb3
fun interface F : (String) -> String
class RH<F>
fun f(h: RH<F>): RH<out (Nothing) -> Any?> = h
fun g(h: RH<(String) -> String>): RH<out (Nothing) -> Any?> = h
fun i(h: RH<F>): List<RH<out (Nothing) -> Any?>> = listOf(h)
