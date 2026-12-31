package forms.oh19
interface I<T : Comparable<T>, U : T> { fun <T : U> f(x: T, u: U): Map<T, U> = mapOf() }
class J : I<Int, Int>
