// K2: unresolved reference 'add' on receiver of type 'List<Int>'.
fun h(x: Int): Map<String, List<Int>> = buildMap { getOrPut("a") { mutableListOf() }.add(x) }
fun box() = if (h(1)["a"]!![0] == 1) "OK" else "no"
