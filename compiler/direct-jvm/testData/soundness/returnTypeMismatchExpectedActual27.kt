// K2: return type mismatch: expected 'Unit?', actual 'Int'.
fun f(): Unit { val x: Unit? = 1.let { 5 } }
