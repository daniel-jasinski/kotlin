// K2: initializer is prohibited here because this property has no backing field.
class A(val field: Int)
val my: String = "O"
    get() { A(field = 1); return "x" }
