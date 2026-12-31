package forms.co12
@JvmName("n1") fun <A, B : List<A>> of(x: A, y: B) = 1
@JvmName("n2") fun <A, B : List<A>> of(y: B, x: A) = 2
