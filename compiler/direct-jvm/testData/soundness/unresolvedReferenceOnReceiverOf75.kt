// K2: unresolved reference 'length' on receiver of type 'Nothing'.
fun g(): Nothing? = null
fun f() { val a = g(); if (a is String) { a.length } }
