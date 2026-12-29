// K2: type parameter annotations are prohibited inside 'where' clauses. Consider moving the annotations to the type parameter declaration.
class A<T> where @Suppress("x") T : Any
