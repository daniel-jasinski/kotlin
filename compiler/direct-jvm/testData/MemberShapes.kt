package samples.storage

@JvmInline
value class Label private constructor(val text: String) {
    val display get(): String = "[$text]"
    fun accepts(input: String): Boolean = text == input
    override fun toString(): String = display

    companion object {
        operator fun invoke(raw: String): Label = Label(raw.removeSuffix("!"))
    }
}

object Labels {
    val first = Label("oval!")
    val second = Label("triangle")
    val options: List<Label> = listOf(second, first)
    fun accepts(value: String): Boolean = options.any { it.accepts(value) }
    fun excludes(value: String): Boolean = options.none { it.accepts(value) }
    fun unanimous(value: String): Boolean = options.all { it.accepts(value) }
}
