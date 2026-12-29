// K2: initializer type mismatch: expected 'Unit', actual 'Int'.
fun max(x: Int, y: Int) { val u: Unit = if (x <= y) { y } else { x } }
