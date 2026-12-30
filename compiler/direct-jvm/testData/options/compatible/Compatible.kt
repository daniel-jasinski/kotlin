@JvmDefaultWithoutCompatibility
interface Without<T> { fun same(value: T): T = value; val name: String get() = "without" }
interface With<T> { fun same(value: T): T = value; val name: String get() = "with" }
class OfWithout : Without<String>
@JvmDefaultWithoutCompatibility
class WithoutCopies : With<String>
class OfWith : With<String>
interface OverWithout : Without<Int> { fun more() = same(1) }
class OfOver : OverWithout

fun main() = println(listOf(OfWithout().same("a"), WithoutCopies().same("b"), OfWith().same("c"), OfOver().more(), OfOver().same(2)))
