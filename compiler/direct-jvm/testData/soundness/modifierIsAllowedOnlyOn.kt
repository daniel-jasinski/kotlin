// K2: 'lateinit' modifier is allowed only on mutable properties.
class C { lateinit val x: List<Int> field = mutableListOf<Int>() }
