// K2: cannot access 'object A : Any': it is private in file.
// FILE: a.kt
private object A { val s = "" }
// FILE: use.kt
fun use() { A.s }
