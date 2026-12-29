// K2: initializer is prohibited here because this property has no backing field.
open class Y { open val my get() = "K" }
val my: String = "O"
    get() = my + object : Y() { override val my: String get() = "K" }.my
