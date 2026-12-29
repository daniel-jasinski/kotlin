// K2: smart cast to 'String' is impossible, because 'value' is a property that has an open or custom getter.
open class CV { open val value: Any = 1 }
 fun g(k: CV): Int { return if (k.value is String) k.value.length else 1 }
