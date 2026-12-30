// K2: target set of container annotation '/Rs' must be a subset of the target set of contained annotation '/Ro'.
import java.lang.annotation.Repeatable
annotation class Rs(val value: Array<Ro>)
@Repeatable(value = Rs::class) @Target(AnnotationTarget.CLASS) annotation class Ro(val i: Int)
@Ro(1) @Ro(2) class X
