// K2: property must be initialized or be abstract.
class C(b: List<Int>) { val a: String; init { b.let { val f = { a = "" }; f() } } }
