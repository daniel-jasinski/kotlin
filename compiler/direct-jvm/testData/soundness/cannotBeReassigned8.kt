// K2: 'val' cannot be reassigned.
fun f(size: Int): Int { val r: Int
 do { r = 1; if (size == 0) continue } while (true)
 return r }
