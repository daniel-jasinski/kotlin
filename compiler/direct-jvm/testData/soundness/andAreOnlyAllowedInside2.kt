// K2: 'break' and 'continue' are only allowed inside loops.
fun f(l: List<Int>) { while (l.any { if (it > 2) break; true }) { } }
