// WITH_STDLIB
import java.lang.annotation.Repeatable
import java.lang.annotation.Retention
import java.lang.annotation.RetentionPolicy
@Repeatable(Ds::class)
@kotlin.annotation.Repeatable
@Retention(RetentionPolicy.SOURCE)
@Target(AnnotationTarget.ANNOTATION_CLASS, AnnotationTarget.FUNCTION)
annotation class D(val path: String)
@Retention(RetentionPolicy.SOURCE)
@Target(AnnotationTarget.ANNOTATION_CLASS, AnnotationTarget.FUNCTION)
annotation class Ds(vararg val value: D)
@D("a") @D("b") fun f() {}
@Retention(RetentionPolicy.SOURCE)
@Target(AnnotationTarget.FUNCTION)
annotation class A(val s: String)
@java.lang.annotation.Retention(RetentionPolicy.RUNTIME) annotation class B
@java.lang.annotation.Retention(RetentionPolicy.CLASS) annotation class C
@A("x") @B @C fun g() {}
fun found(): String = object {}.javaClass.enclosingMethod.declaringClass.getMethod("g").annotations.joinToString()
fun box(): String = found().let { if (it == "@B()") "OK" else it }
