package forms.ga5
open class A<T>; class B<T> : A<List<T>>() { fun get(): T = TODO() }
fun f(x: A<List<String>>) = if (x is B) x.get().length else 0
