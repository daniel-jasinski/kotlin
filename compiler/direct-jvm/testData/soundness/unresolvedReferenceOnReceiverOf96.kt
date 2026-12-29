// K2: unresolved reference 'a' on receiver of type 'String'.
val b: String.() -> String = { this }
val a: (String) -> String = b
fun box() = "2".a()
