// K2: 'remove' overrides nothing. Potential signatures for overriding
class C2 : java.util.HashMap<String, Int>() { override fun remove(key: Any, d: Int) = true }
