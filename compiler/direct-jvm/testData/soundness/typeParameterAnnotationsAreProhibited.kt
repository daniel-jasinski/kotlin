// K2: type parameter annotations are prohibited inside 'where' clauses. Consider moving the annotations to the type parameter declaration.
annotation class An
fun <T> f() where @An T : Any {}
