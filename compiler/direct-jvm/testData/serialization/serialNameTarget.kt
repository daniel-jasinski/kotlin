import kotlinx.serialization.*

@Serializable class A(val x: Int) { @SerialName("q") fun f() {} }
