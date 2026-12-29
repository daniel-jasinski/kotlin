// K2: smart cast to 'String' is impossible, because 'value' is a property that has an open or custom getter.
open class CV(open val value: Any)
open class KV(value: Any) : CV(value) { 
 fun g(): Int { return if (value is String) value.length else 1 } }
