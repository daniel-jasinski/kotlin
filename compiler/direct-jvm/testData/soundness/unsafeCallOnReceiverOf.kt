// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun f(l: List<String>) { var x: String? = null; val n = l.sumOf { x = it; x.length }; x.length }
