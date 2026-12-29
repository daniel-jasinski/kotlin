// FILE: a2.kt
package a2

fun f(d: Double?): Int { if (d?.equals(1.0) ?: throw Exception()) return 1; return d.compareTo(2.0) }

// FILE: a3.kt
package a3

fun f(d: String?): Int { if (d?.equals("") ?: throw Exception()) return 1; return d.length }

// FILE: a4.kt
package a4

fun f(d: String?): Int { if (d?.isEmpty() ?: throw Exception()) return 1; return d.length }

// FILE: a5.kt
package a5

fun f(d: String?): Int { val b = d?.isEmpty() ?: throw Exception(); return d.length }

// FILE: a6.kt
package a6

fun f(d: String?): Int { if (d?.isEmpty() ?: return 1) { return d.length }; return 2 }

// FILE: a7.kt
package a7

fun f(d: String?): Int { if (d?.isEmpty() ?: return 1) { }; return d.length }

// FILE: a8.kt
package a8

fun f(d: String?): Int { if (!(d?.isEmpty() ?: return 1)) { return d.length }; return 1 }

// FILE: a9.kt
package a9

fun f(d: String?): Int { while (d?.isEmpty() ?: return 1) { }; return d.length }

// FILE: b3.kt
package b3

fun f(d: String?): Int { if ((d?.isEmpty() ?: return 1) && d.length == 1) return d.length; return 1 }

// FILE: b4.kt
package b4

fun f(d: String?): Int { return if (d?.isEmpty() ?: return 1) 1 else d.length }

// FILE: b5.kt
package b5

fun f(d: String?): Int { d?.isEmpty() ?: return 1; return d.length }

// FILE: b6.kt
package b6

fun f(d: String?): Int { when { d?.isEmpty() ?: return 1 -> return 1; else -> return d.length } }

// FILE: box.kt
fun box(): String {
    return "OK"
}
