// JVM_DEFAULT_MODE: enable
@JvmInline value class Packed(val value: Long)
@JvmInline value class Named(val value: String)
@JvmInline value class Maybe(val value: String?)
interface Item<out T> {
    val item: T
    val packed: Packed get() = Packed(1)
    val named: Named get() = Named("n")
    val open: Packed? get() = null
    val maybe: Maybe? get() = null
    fun make(list: List<Packed>): Packed = list.first()
    fun name(): Named = Named("m")
    fun none(): Packed? = null
    val count: Int get() = 1
    fun number(): Int? = 2
}

private fun result(): String = Class.forName("Item\$DefaultImpls").declaredMethods.map { it.name.substringBefore('-') + ":" + it.genericReturnType.typeName }.sorted().joinToString()

fun box(): String = result().let {
    if (it == "getCount:int, getMaybe:Maybe, getNamed:java.lang.String, getOpen:Packed, getPacked:long, make:long, name:java.lang.String, none:Packed, number:java.lang.Integer") "OK" else it
}
