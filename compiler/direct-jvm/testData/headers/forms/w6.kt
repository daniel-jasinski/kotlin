package forms.w6
class C<A, B>(val x: (A) -> B, val y: (B) -> A)
inline fun f(noinline m: (String) -> Int) = C(m, { throw Error() })
