// K2: property must be initialized or be abstract.
class C(b: List<Int>) { val a: String; init { for (i in b) "".let { a = it } } }
