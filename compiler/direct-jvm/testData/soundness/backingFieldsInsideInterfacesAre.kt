// K2: backing fields inside interfaces are prohibited.
interface I { val x: List<Int> field = mutableListOf<Int>() }
