package layers

open class Store<K : Any, V>(protected val initial: Map<K, V>) {
    private val values = LinkedHashMap(initial)
    var changes: Int = 0
        protected set

    operator fun get(key: K): V? = values[key]
    open operator fun set(key: K, value: V) { values[key] = value; changes++ }
    fun keys(): Set<K> = values.keys
    protected open fun accept(value: V): Boolean = true
}

object Registry {
    val prices: Store<String, Price> = Store(mapOf("a" to Amount(1)))
    lateinit var last: String
    fun find(name: String): Amount? = prices[name]
}
