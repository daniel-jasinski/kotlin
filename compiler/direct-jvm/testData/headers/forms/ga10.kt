package forms.ga10
fun f(x: Collection<out CharSequence>) = (x as? List)?.get(0)
fun g(x: MutableCollection<in String>) = (x as? MutableList)?.add("")
