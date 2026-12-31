package forms.ga9
fun <T> f(x: Collection<T>): T? = (x as? List)?.get(0)
