// K2: type parameter annotations are prohibited inside 'where' clauses. Consider moving the annotations to the type parameter declaration.
fun <T> f() where @Suppress("x") T : Any {}
