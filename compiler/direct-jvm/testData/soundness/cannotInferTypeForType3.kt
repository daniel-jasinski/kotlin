// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
fun f(s: List<String>) { s.flatMap { a -> a.length }  }
