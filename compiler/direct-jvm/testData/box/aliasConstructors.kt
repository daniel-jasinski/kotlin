// WITH_STDLIB
// The type parameters of a constructor are those of the alias that names the class.
class Two<T, D>(val a: T, val b: D)
typealias WithInt<T> = Two<T, Int>
typealias Named = Two<String, Int>
typealias Turned<A, B> = Two<B, A>
typealias Lists<T> = ArrayList<List<T>>
typealias Counts = HashMap<String, Int>
typealias Flags = Array<Boolean>
class Maybe<T : Any>(val a: T?)
typealias MaybeList<T> = Maybe<List<T>>
class Choice<T> { val by: String; constructor(a: T) { by = "value" }; constructor(b: List<T>) { by = "list" } }
typealias Nested<T> = Choice<List<T>>

fun maybe(x: List<Int>?) = MaybeList(x)

fun box(): String {
    val t: Two<String, Int> = Turned<Int, String>("x", 1)
    val lists = Lists<Int>(3)
    lists.add(listOf(1))
    val make: (String, Int) -> Named = ::Named
    val results = "${WithInt("a", 1).a} ${Named("b", b = 2).b} ${t.a}${t.b} $lists ${Counts(3).size} ${Flags(1) { true }[0]} " +
        "${maybe(null).a} ${make("c", 3).a} ${Nested(listOf(1)).by} ${Nested(listOf(listOf(1))).by}"
    return if (results == "a 2 x1 [[1]] 0 true null c value list") "OK" else results
}
