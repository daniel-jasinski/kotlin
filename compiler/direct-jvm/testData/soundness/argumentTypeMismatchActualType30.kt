// K2: argument type mismatch: actual type is 'Int', but 'String' was expected.
fun f(a: ArrayList<String>?) { val x = a ?: mutableListOf(); x.add(1) }
