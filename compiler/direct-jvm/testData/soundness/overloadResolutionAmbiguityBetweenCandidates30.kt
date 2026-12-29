// K2: overload resolution ambiguity between candidates
fun t(a: Any): Int { a as String; return a.length + (return 2) + a.length }
