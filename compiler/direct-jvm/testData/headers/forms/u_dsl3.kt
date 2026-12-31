package forms.u_dsl3
@DslMarker @Target(AnnotationTarget.CLASS, AnnotationTarget.TYPEALIAS) annotation class X
@X class Foo
class Bar
@X typealias XBar = Bar
typealias XXBar = Pair<XBar, Int>
fun Foo.foo(body: Foo.() -> Unit) = body()
fun Foo.xbar(body: XXBar.() -> Unit) {}
fun t() { Foo().foo { xbar { foo {} } } }
