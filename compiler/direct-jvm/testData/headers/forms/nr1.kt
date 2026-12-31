package forms.nr1
fun f(s: Enum<*>, t: Comparable<*>, e: Class<out Enum<*>>) = 1
interface A<T, S : A<T, S>>
fun f(a: A<*, *>, b: A<out Int, *>) = 1
