// K2: initializer is prohibited here because this property has no backing field.
class A { val field = 1 }
val my: String = "O"
    get() { val l = A().field; return "x" }
