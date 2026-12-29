// K2: property must be initialized or be abstract.
class C(b: Boolean) { val a: String; init { if (b) "".let { a = it } } }
