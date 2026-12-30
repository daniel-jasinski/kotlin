// K2: unsafe call on receiver of nullable type 'A?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
interface A { fun foo(); val b: Nothing }
fun t(x: A?) { if (x?.b ?: return) { x.foo() } }
