// K2: type of 'val keys: MutableSet<String?>' is not a subtype of overridden property 'val keys: MutableSet<String>' defined in 'M'.
abstract class M : java.util.HashMap<String, Int>() { override val keys: MutableSet<String?> get() = null!! }
