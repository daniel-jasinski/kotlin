// K2: return type mismatch: expected 'Array<String>', actual 'Array<String?>'.
fun f(l: ArrayList<String?>): Array<String> = l.toTypedArray()
