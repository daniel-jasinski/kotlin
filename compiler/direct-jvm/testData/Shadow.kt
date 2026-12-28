package demo
@JvmInline value class Name private constructor(val value: String) {
    override fun toString() = value
    companion object { operator fun invoke(value: String) = Name(value) }
}
object Rules {
    fun Name(s: String) = s == "x"
    val admin = Name("admin")
}
