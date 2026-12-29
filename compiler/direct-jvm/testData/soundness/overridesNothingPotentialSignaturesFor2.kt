// K2: 'get' overrides nothing. Potential signatures for overriding
class C2 : java.util.HashMap<String, Int>() { override fun get(key: Any?) = 123 }
