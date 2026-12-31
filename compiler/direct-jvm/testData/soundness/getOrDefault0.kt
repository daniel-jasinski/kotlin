// K2: 'getOrDefault' overrides nothing. Potential signatures for overriding:
abstract class C2 : java.util.HashMap<Any, Int>() { override fun getOrDefault(key: Any, d: Int?) = 123 }
