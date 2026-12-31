// K2: type argument is not within its bounds: type parameter 'S (of interface A<T, S : A<T, S>>)' must be subtype o
interface A<T, S : A<T, S>>
interface B : A<Int, B>
fun f(a: A<in String, B>) = 1
