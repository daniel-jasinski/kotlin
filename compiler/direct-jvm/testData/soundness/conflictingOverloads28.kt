// K2: conflicting overloads:
@JvmName("n1") fun <A, B : A> of(x: A, y: B) = 1
@JvmName("n2") fun <A : B, B> of(x: A, y: B) = 2
