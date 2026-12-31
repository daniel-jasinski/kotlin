package forms.na19
fun r(b: ByteArray, n: () -> Int): Int { while (true) { val x = n(); if (x > 1) return x } }
fun r2(n: () -> Int): Int { do { val x = n(); if (x > 1) return x } while (true) }
