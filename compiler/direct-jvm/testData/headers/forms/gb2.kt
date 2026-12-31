package forms.gb2
sealed class A<out T> { class X<out T>(val v: T) : A<T>(); object Y : A<Nothing>()
  fun g(): T? = if (this is X) v else null
  fun <R> m(f: (T) -> R): A<R> = when (this) { is X -> X(f(v)); is Y -> this }
  fun c() = (this as X).v
  fun d() = (this as? X)?.v
}
