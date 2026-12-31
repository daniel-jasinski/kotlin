package forms.w7
inline fun f(noinline m: (String) -> Int): () -> Nothing? = { m(""); null }
inline fun g(noinline m: (String) -> Nothing): () -> Nothing = { m("") }
inline fun h(noinline m: (String) -> Nothing): () -> Any = { m("") }
inline fun i(noinline m: (String) -> Int): (Int, String) -> Nothing = { a, b -> m(b); throw Error() }
