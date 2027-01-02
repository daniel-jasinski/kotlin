// K2: ambiguity between assign operator candidates:
operator fun List<MutableList<Int>>.set(i: Int, x: List<Int>) { }
fun box(): String { val l = listOf(mutableListOf(1)); l[0] += 7; return "$l" }
