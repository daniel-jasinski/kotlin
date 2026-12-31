package forms.ga3
open class A<T>; class B<T> : A<T>() { fun get(): T = TODO() }
fun f(x: A<String>) = if (x is B) x.get().length else 0
