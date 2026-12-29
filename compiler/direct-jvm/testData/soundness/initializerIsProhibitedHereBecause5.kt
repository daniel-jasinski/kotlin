// K2: initializer is prohibited here because this property has no backing field.
val my: String = "O"
    get() { val l = "a".field; return "x" }
val String.field get() = 1
