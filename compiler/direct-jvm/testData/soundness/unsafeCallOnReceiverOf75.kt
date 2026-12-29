// K2: unsafe call on receiver of nullable type 'A?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
class A { val a = 1 }
fun A?.f(): Int { if (this != null) return 1 else if (this != null) return a; return 2 }
