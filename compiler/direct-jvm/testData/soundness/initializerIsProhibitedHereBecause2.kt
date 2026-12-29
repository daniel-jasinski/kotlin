// K2: initializer is prohibited here because this property has no backing field.
val my: String = "O"
    get() = object { val q: String = "K"; get() = field }.q
