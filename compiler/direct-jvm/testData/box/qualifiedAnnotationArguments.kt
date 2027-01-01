// WITH_STDLIB
package p.q
@Retention(AnnotationRetention.RUNTIME) annotation class Subs(val value: Array<Sub>) { @Retention(AnnotationRetention.RUNTIME) annotation class In(val x: Int) }
@Retention(AnnotationRetention.RUNTIME) annotation class Sub(val value: kotlin.reflect.KClass<*>, val name: String = "")
@Retention(AnnotationRetention.RUNTIME) annotation class W(val i: Subs.In)
class A
@W(p.q.Subs.In(4)) @Subs(value = [p.q.Sub(value = A::class, name = "x")]) class X
fun box() = X::class.java.getAnnotation(W::class.java).let { if (it.i.x == 4) "OK" else "fail" }
