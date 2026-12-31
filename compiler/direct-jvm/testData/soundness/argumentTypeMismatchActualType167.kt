// K2: argument type mismatch: actual type is 'B<CapturedType(*), String>', but 'B<String, B<*, String>>' was expect
interface A<out T : B<F, E>, F, out E : B<T, F>> { fun copy(t: @UnsafeVariance T, f: F, e: @UnsafeVariance E): A<T, F, E> }
interface B<out X, out Y>
fun foo(a: A<*, String, B<*, String>>, b1: B<*, String>, b2: B<*, *>, b3: B<String, B<*, String>>) = a.copy(b1, "", b1)
