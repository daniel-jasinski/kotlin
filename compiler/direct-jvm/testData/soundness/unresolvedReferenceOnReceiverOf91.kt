// K2: unresolved reference 'a' on receiver of type 'String'.
val x: String.() -> String = { this }
fun box(): String { val a: (String) -> String by ::x
 return "2".a() }
