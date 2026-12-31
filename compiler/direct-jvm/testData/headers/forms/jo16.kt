package forms.jo16
fun h(a: (List<Int>) -> Int, b: (Collection<Number>) -> Int, c: Boolean) = if (c) a else b
fun i(a: suspend (List<Int>) -> Int, b: suspend (Collection<Number>) -> Int, c: Boolean) = if (c) a else b
fun j(a: List<Int>.() -> Int, b: Collection<Number>.() -> Int, c: Boolean) = if (c) a else b
fun k(a: (Int) -> Int, b: (Long) -> Int, c: Boolean) = if (c) a else b
fun l(a: (Int?) -> Int, b: (Long?) -> Int, c: Boolean) = if (c) a else b
