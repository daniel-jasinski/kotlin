// K2: unsafe call on receiver of nullable type 'Double?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
class C { val d: Double? = 1.0; fun f() = d.compareTo(2.0) }
