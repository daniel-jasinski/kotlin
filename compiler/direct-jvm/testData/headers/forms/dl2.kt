package forms.dl2
context(a: Int, b: String) fun f(x: Int) = 1
@JvmName("x") context(b: String, a: Int) fun f(x: String) = 1
