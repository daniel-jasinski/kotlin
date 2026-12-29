// K2: smart cast to 'String' is impossible, because 'value' is a property that has an open or custom getter.
open class CV { open val value: Any get() = 1 }
final class KV : CV() 
 fun g(k: KV): Int { return if (k.value is String) k.value.length else 1 }
