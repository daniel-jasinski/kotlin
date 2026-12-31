package forms.oc25
interface I<T> { fun <T> f(x: T): T = x }
class J<K>(i: I<K>) : I<K> by i
