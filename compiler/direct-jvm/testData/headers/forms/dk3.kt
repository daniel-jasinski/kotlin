package forms.dk3
interface A<T>; interface B<T> : A<T> { val q: T }
fun f(c: A<in Int>) = if (c is B) c.q else 1
fun g(c: A<out Int>) = if (c is B) c.q else 1
fun h(c: A<*>) = if (c is B) c.q else 1
fun i(c: A<*>) = c as B
fun j(c: A<out Int>?) = c as? B
