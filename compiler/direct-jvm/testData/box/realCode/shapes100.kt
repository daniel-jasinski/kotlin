// FILE: a1.kt
package a1

class B<T> { var c: (T) -> Unit = { s = it }
 private var s: T = null as T }

// FILE: a2.kt
package a2

class B { var c: () -> Unit = { s = 1 }
 private var s: Int = 0 }

// FILE: a3.kt
package a3

class B { val c = run { s = 1 }
 private var s: Int = 0 }

// FILE: a4.kt
package a4

class B { init { run { s = 1 } }
 private var s: Int = 0 }

// FILE: a6.kt
package a6

class B { init { val f = { s = 1 }
 f() }
 private var s: Int = 2 }

// FILE: a7.kt
package a7

class B { init { fun g() { s = 1 }
 g() }
 private var s: Int = 2 }

// FILE: a8.kt
package a8

class B { init { object { fun g() { s = 1 } } }
 private var s: Int = 2 }

// FILE: a9.kt
package a9

class B { val c: Int get() { s = 1; return s }
 private var s: Int = 2 }

// FILE: box.kt
fun box(): String {
    return "OK"
}
