// K2: initializer type mismatch: expected 'Int?', actual 'String?'.
fun f(x: String?, z: Int): Int { if (x == null || z == 1) { val y: Int? = x; return 1 }; return x.length }
