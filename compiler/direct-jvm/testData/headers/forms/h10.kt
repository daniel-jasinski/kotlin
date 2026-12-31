package forms.h10
inline fun <reified T> h(): Class<T> { return T::class.java as Class<T> }
