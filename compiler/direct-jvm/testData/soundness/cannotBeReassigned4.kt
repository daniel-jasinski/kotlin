// K2: 'val' cannot be reassigned.
class C(b: List<Int>) { val a: String; init { "".let { a = it }; a = "" } }
