// K2: unresolved reference 'length' on receiver of type 'Any'.
fun f() { var x: Any? = null; while (x != 1) { if (x == "a") { val e = x; e.length }; x = "b" } }
