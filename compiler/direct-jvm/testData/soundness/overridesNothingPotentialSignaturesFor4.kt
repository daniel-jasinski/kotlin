// K2: 'containsKey' overrides nothing. Potential signatures for overriding
class C2 : java.util.HashMap<String, Int>() { override fun containsKey(key: Any?) = true }
