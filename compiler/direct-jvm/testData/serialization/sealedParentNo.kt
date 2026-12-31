import kotlinx.serialization.*

@Serializable sealed class P { class A : P() }
@Serializable class C(val a: P.A)
