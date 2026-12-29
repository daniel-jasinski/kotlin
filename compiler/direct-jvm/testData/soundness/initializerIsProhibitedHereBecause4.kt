// K2: initializer is prohibited here because this property has no backing field.
val my: String = "O"
    get() { val l = { field: Int -> field }; return "x" }
