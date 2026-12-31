import kotlinx.serialization.*

@Serializable open class B(open val a: Int = 1)
@Serializable class A(override val a: Int) : B()
