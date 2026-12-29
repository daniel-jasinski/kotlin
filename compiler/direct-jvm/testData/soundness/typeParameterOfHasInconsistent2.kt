// K2: type parameter 'P1' of 'interface Function1<in P1, out R> : Function<R>' has inconsistent values: Int, String.
interface I : (Int) -> Int, String.() -> Unit
