// K2: only classes are allowed on the left-hand side of a class literal.
val b = Array<List<*>>::class
val c = Array<Comparable<Int>>::class
val d = Array<Any?>::class
val e = Array<Unit>::class
val f = Array<() -> Unit>::class
val g = Array<UInt>::class
