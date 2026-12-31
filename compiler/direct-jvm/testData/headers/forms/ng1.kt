package forms.ng1
fun <T : Comparable<T>> f(a: MutableList<out T>, b: MutableList<out T>) = listOf(a[0], b[0])
fun <T : Comparable<T>> g(a: MutableList<out T>, b: MutableList<out T>, c: Boolean) = if (c) a[0] else b[0]
fun <T : Comparable<T>?> h(a: MutableList<out T>, b: MutableList<out T>, c: Boolean) = if (c) a[0] else b[0]
fun <T : Comparable<T>> i(a: MutableList<out T>, b: MutableList<out T?>, c: Boolean) = if (c) a[0] else b[0]
