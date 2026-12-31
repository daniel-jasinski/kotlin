import kotlinx.serialization.*

@Serializable class A(val a: Int) { @Transient val x: Int; init { x = 3 } }
