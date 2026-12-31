package forms.pa4
data class `P(x)`(val a: Int, val b: `P(x)`?) { inline fun f(g: (`P(x)`) -> Int) = g(this) }
fun f(p: `P(x)`) = p.f { it.a } + p.copy(a = 2).hashCode()
sealed interface `S()` { object `O()` : `S()`; class `K()` : `S()` }
fun h(s: `S()`) = when (s) { `S()`.`O()` -> 1; is `S()`.`K()` -> 2 }
annotation class `N()`(val x: kotlin.reflect.KClass<*> = `S()`::class)
@`N()`(`P(x)`::class) fun u() { class `L()`(val x: Int); println(`L()`(1)); val z = "\uE000"; println("(") }
