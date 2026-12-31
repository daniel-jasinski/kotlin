// K2: only classes are allowed on the left-hand side of a class literal.
val a = Array<String>::class
val b = Array<Array<Int>>::class.java
val c = Array<Array<Int?>?>::class
val d = Array<IntArray>::class
val e = Array<List<String>>::class
