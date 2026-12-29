// K2: cannot access 'class A : Any': it is private in file.
// FILE: a.kt
private class A(@Deprecated("") val s: String)
// FILE: use.kt
fun use() { A("").s }
