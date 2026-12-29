// K2: 'indexOf' overrides nothing. Potential signatures for overriding
class C2 : java.util.ArrayList<String>() { override fun indexOf(key: Any?) = 1 }
