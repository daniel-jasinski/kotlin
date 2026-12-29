// K2: initializer type mismatch: expected 'ArrayList<String>', actual '(Mutable)List<String>!'.
fun f(b: Boolean) { val s = if (b) arrayListOf("a") else java.util.Collections.emptyList(); val t: ArrayList<String> = s }
