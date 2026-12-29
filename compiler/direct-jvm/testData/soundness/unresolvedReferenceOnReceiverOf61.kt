// K2: unresolved reference 'add' on receiver of type 'List<Int>'.
class C { val x: List<Int> field = mutableListOf(1) }
fun f(c: C) = c.x.add(1)
