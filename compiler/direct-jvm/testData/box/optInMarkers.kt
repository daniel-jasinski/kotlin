// WITH_STDLIB
@RequiresOptIn(message = "WARNING: careful", level = RequiresOptIn.Level.ERROR)
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY, AnnotationTarget.CONSTRUCTOR)
annotation class Careful

@Careful class Sharp(val n: Int) { fun twice() = n * 2; companion object { val zero = 0 } }
@Careful fun sharp() = 3
interface Tool { @Careful fun use(): Int }
class Knife : Tool { @Careful override fun use() = Sharp(4).twice() }
class Fork : Tool { @OptIn(Careful::class) override fun use() = sharp() }
@OptIn(Careful::class) fun all() = Knife().use() + Fork().use() + Sharp.zero
@Careful fun more() = all() + sharp()
fun one(): Int { @OptIn(Careful::class) val n = sharp(); return n + n }

@OptIn(Careful::class)
fun box(): String {
    check(all() == 11 && one() == 6 && more() == 14)
    return if (Fork().use() == 3) "OK" else "fail"
}
