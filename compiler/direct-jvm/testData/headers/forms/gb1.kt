package forms.gb1
sealed class A<T> { class X<T>(val v: T) : A<T>(); object Y : A<Nothing>()
  fun g(): T? = if (this is X) v else null
  fun h(): T? { if (this !is X) return null; return v }
  fun <R> m(f: (T) -> R): A<R> = when (this) { is X -> X(f(v)); is Y -> TODO() }
}
