// K2: 'getOrDefault' overrides nothing. Potential signatures for overriding
class C2 : java.util.HashMap<String, Int>() { override fun getOrDefault(key: Any, d: Int) = 123 }
