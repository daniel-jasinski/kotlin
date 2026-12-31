// K2: operator '!=' cannot be applied to 'Int?' and 'String'.
class CM<K, T : Any>(val maps: List<Map<K, T>>) { operator fun get(k: K): T? { return maps.firstNotNullOfOrNull { it[k] } } }
fun b() = CM(listOf(mapOf(), mapOf(1 to 1)))[1]
fun a() = b().let { it != "OK" }
