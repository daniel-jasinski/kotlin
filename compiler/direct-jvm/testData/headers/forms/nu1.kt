package forms.nu1
fun f(a: StringBuilder): Int { synchronized(a) { a.apply { val q = length; return q.also { println("$it") } } } }
