// K2: property must be initialized or be abstract.
class C(b: Boolean) { val a: String; init { "".let { if (b) return@let; a = it } } }
