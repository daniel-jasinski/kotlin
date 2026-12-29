// K2: unresolved reference 'a' on receiver of type 'String'.
val x: String.() -> String = { this }
val a: (String) -> String by ::x
fun box() = "2".a()
