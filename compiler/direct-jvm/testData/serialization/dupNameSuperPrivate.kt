import kotlinx.serialization.*

@Serializable open class B { private val a: Int = 1; fun g() = a }
@Serializable class A(val a: Int) : B()
