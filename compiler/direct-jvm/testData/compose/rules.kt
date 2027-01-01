// CASE: classDelegateToComposablePropertyInComposable
import androidx.compose.runtime.Composable

interface A

interface B {
    val property: A @Composable get() = TODO()
}

@Composable fun Test(b: B) {
    val a = object : A by b.property {}
    println(a)
}
// CASE: classDelegateToComposablePropertyInNonComposable
import androidx.compose.runtime.Composable

interface A

interface B {
    val property: A @Composable get() = TODO()
}

fun Test(b: B) {
    val a = object : A by b.property {}
    println(a)
}
// CASE: keyFunctionWithZeroParams
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key

@Composable fun Test(a: String) {
    key { println(a) }
    key(a) { println(a) }
}
// CASE: cTypeAlias
import androidx.compose.runtime.*
typealias Content = @Composable () -> Unit
@Composable fun C() {}
@Composable fun C2(content: Content) { content() }
@Composable fun C3() {
    val inner: Content = { C() }
    C2 { C() }
    C2 { inner() }
}
// CASE: cfromAnnotatedComposableFunInterface
import androidx.compose.runtime.Composable

fun interface A { @Composable fun f() }
@Composable fun B() {
  val f = @Composable { B() }
  A(f)
}
// CASE: cfromC
import androidx.compose.runtime.*

@Composable fun C() {}
@Composable fun C2() { C() }
// CASE: cfromComposableFunInterfaceArgument
import androidx.compose.runtime.Composable

fun interface A { @Composable fun f() }

@Composable fun B(a: (A) -> Unit) { a { B(a) } }
// CASE: cfromComposableFunInterface
import androidx.compose.runtime.Composable

fun interface A { @Composable fun f() }
@Composable fun B() { A { B() } }
// CASE: cfromComposableTypeAliasFunInterface
import androidx.compose.runtime.Composable

fun interface A { @Composable fun f() }
typealias B = A

@Composable fun C() { A { C() } }
// CASE: cfromNC
import androidx.compose.runtime.*

@Composable fun C() {}
fun NC() { C() }
// CASE: cfromNonComposableFunInterfaceArgument
import androidx.compose.runtime.Composable

fun interface A { fun f() }

@Composable fun B(a: (A) -> Unit) {
  a {
    B(a)
  }
}
// CASE: cfromNonComposableFunInterface
import androidx.compose.runtime.Composable

fun interface A { fun f() }
@Composable fun B() {
  A {
    B()
  }
}
// CASE: cinCLambdaArg
import androidx.compose.runtime.*
@Composable fun C() { }
@Composable fun C2(lambda: @Composable () -> Unit) { lambda() }
@Composable fun C3() {
    C2 {
        C()
    }
}
// CASE: cinCPropGetter
import androidx.compose.runtime.*
@Composable fun C(): Int { return 123 }
val cProp: Int @Composable get() = C()
// CASE: cinCrossinlineNCLambdaArg
import androidx.compose.runtime.*
@Composable fun C() { }
inline fun CrossinlineNC(crossinline lambda: () -> Unit) { lambda() }
@Composable fun C3() {
    CrossinlineNC {
        C()
    }
}
// CASE: cinInlinedNCLambdaArg
import androidx.compose.runtime.*
@Composable fun C() { }
inline fun InlineNC(lambda: () -> Unit) { lambda() }
@Composable fun C3() {
    InlineNC {
        C()
    }
}
// CASE: cinLambdaArgOfC
import androidx.compose.runtime.*
@Composable fun C() { }
@Composable fun C2(lambda: () -> Unit) { lambda() }
@Composable fun C3() {
    C2 {
        C()
    }
}
// CASE: cinLambdaArgOfNC
import androidx.compose.runtime.*
@Composable fun C() { }
fun NC(lambda: () -> Unit) { lambda() }
@Composable fun C3() {
    NC {
        C()
    }
}
// CASE: cinNCPropGetter
import androidx.compose.runtime.*
@Composable fun C(): Int { return 123 }
val ncProp: Int get() = C()
// CASE: cinNestedInlinedNCLambdaArg
import androidx.compose.runtime.*
@Composable fun C() { }
inline fun InlineNC(lambda: () -> Unit) { lambda() }
@Composable fun C3() {
    InlineNC {
        InlineNC {
            C()
        }
    }
}
// CASE: cinNoinlineNCLambdaArg
import androidx.compose.runtime.*
@Composable fun C() { }
inline fun NoinlineNC(noinline lambda: () -> Unit) { lambda() }
@Composable fun C3() {
    NoinlineNC {
        C()
    }
}
// CASE: cinTopLevelInitializer
import androidx.compose.runtime.*
@Composable fun C(): Int { return 123 }
val ncProp: Int = C()
// CASE: composableCallInsideNonComposableNonInlinedLambda
import androidx.compose.runtime.Composable

@Composable fun ComposableFunction() {}

fun functionThatTakesALambda(content: () -> Unit) { content() }

fun NonComposableFunction() {
    functionThatTakesALambda {
        ComposableFunction()  // invocation
    }
}
// CASE: composableFunInterfaceInNonComposableFunction
import androidx.compose.runtime.Composable

fun interface FunInterfaceWithComposable {
    @Composable fun content()
}

fun Test1() {
    val funInterfaceWithComposable = FunInterfaceWithComposable {
        TODO()
    }
    println(funInterfaceWithComposable) // use it to avoid UNUSED warning
}

fun Test2() {
    val funInterfaceWithComposable = FunInterfaceWithComposable {
        TODO()
    }
    funInterfaceWithComposable.content()
}
// CASE: composableInsideInlineInsideLocal
import androidx.compose.runtime.Composable

@Composable
fun ListTest(list: List<Any>) {
    fun test() {
        list.flatMap { Test(it) }
    }
    test()
}

@Composable
fun Test(any: Any): List<Any> = TODO(any.toString())
// CASE: composableInsideInlineWithOverload
import androidx.compose.runtime.Composable

@Composable
fun ListTest(list: List<Any>) {
    list.flatMap { Test(it) }
}

@Composable
fun Test(any: Any): List<Any> = TODO(any.toString())
// CASE: composableLambdaToAll
import androidx.compose.runtime.*

fun foo() {
    val lambda = @Composable { }
    println(lambda)  // println accepts Any, verify no type mismatach.
}
// CASE: composablePropertyReference
import androidx.compose.runtime.Composable

val prop: Int get() = 1

val globalProp: Int
    @Composable get() = 1

class A {
    val bar: String @Composable get() = TODO()
}

@Composable fun Test(a: A) {
    println(a::bar) // use it to avoid UNUSED warning
    println(::globalProp) // use it to avoid UNUSED warning
    println(::prop) // use it to avoid UNUSED warning
}
// CASE: composableReporting001
import androidx.compose.runtime.*;

@Composable
fun Leaf() {}

fun myStatelessFunctionalComponent() {
    Leaf()
}
// CASE: composableReporting001_1
import androidx.compose.runtime.*;

@Composable
fun Leaf() {}

@Composable
fun myStatelessFunctionalComponent() {
    Leaf()
}

@Composable
fun foo() {
    myStatelessFunctionalComponent()
}
// CASE: composableReporting002
import androidx.compose.runtime.*;

@Composable
fun Leaf() {}

val myLambda1 = { Leaf() }
val myLambda2: () -> Unit = { Leaf() }
// CASE: composableReporting002_1
import androidx.compose.runtime.*;

@Composable
fun Leaf() {}

val myLambda1 = @Composable { Leaf() }
val myLambda2: @Composable ()->Unit = { Leaf() }
// CASE: composableReporting006
import androidx.compose.runtime.*;

@Composable
fun Leaf() {}

fun foo() {
    val bar = {
        Leaf()
    }
    bar()
    System.out.println(bar)
}
// CASE: composableReporting006_1
import androidx.compose.runtime.*;

@Composable
fun Leaf() {}

@Composable
fun foo() {
    val bar = @Composable {
        Leaf()
    }
    bar()
    System.out.println(bar)
}
// CASE: composableReporting007
import androidx.compose.runtime.*;

fun foo(content: @Composable ()->Unit) {
    content()
}
// CASE: composableReporting008
import androidx.compose.runtime.*;

@Composable fun Leaf() {}

fun foo() {
    val bar: @Composable ()->Unit = @Composable {
        Leaf()
    }
    bar()
    System.out.println(bar)
}
// CASE: composableReporting009
import androidx.compose.runtime.*;

@Composable fun Leaf() {}

@Composable
fun myStatelessFunctionalComponent() {
    Leaf()
}

fun noise() {
    myStatelessFunctionalComponent()
}
// CASE: composableReporting017
import androidx.compose.runtime.*;

@Composable fun Leaf() {}

@Composable
fun Foo(content: ()->Unit) {
    content()
}

@Composable
fun test() {
    Foo { Leaf() }
}
// CASE: composableReporting017_1
import androidx.compose.runtime.*;

@Composable fun Leaf() {}

@Composable
fun Foo(content: ()->Unit) {
    content()
}

@Composable
fun test() {
    Foo { Leaf() }
}
// CASE: composableReporting018
import androidx.compose.runtime.*;

@Composable
fun Leaf() {}

fun foo() {
    val myVariable: ()->Unit = @Composable { Leaf() }
    System.out.println(myVariable)
}
// CASE: composableReporting018_1
import androidx.compose.runtime.*;

@Composable
fun Leaf() {}

fun foo() {
    val myVariable: ()->Unit ${"="} ${"@Composable { Leaf() }"}
    System.out.println(myVariable)
}
// CASE: composableReporting021
import androidx.compose.runtime.*;

@Composable
fun Leaf() {}

@Composable
fun foo() {
    val myList = listOf(1,2,3,4,5)
    myList.forEach @Composable { value: Int ->
        Leaf()
        System.out.println(value)
    }
}
// CASE: composableReporting022
import androidx.compose.runtime.*;

@Composable
fun Leaf() {}

fun foo() {
    val myList = listOf(1,2,3,4,5)
    myList.forEach { value: Int ->
        Leaf()
        println(value)
    }
}
// CASE: composableReporting023
import androidx.compose.runtime.*;

@Composable
fun Leaf() {}

@Composable
fun foo() {
    val myList = listOf(1,2,3,4,5)
    myList.forEach { value: Int ->
        Leaf()
        println(value)
    }
}
// CASE: composableReporting024
import androidx.compose.runtime.*

var x: (@Composable () -> Unit)? = null

class Foo
fun Foo.setContent(content: @Composable () -> Unit) {
    x = content
}

@Composable
fun Leaf() {}

fun Example(foo: Foo) {
    foo.setContent { Leaf() }
}
// CASE: composableReporting024x
import androidx.compose.runtime.*

var x: (@Composable () -> Unit)? = null

fun Example(content: @Composable () -> Unit) {
    x = content
    content()
}
// CASE: composableReporting025
import androidx.compose.runtime.*;

@Composable
fun Leaf() {}

@Composable
fun foo() {
    listOf(1,2,3,4,5).forEach { Leaf() }
}
// CASE: composableReporting026
import androidx.compose.runtime.*;

@Composable
fun Leaf() {}

@Composable
fun Group(content: @Composable () -> Unit) { content() }

@Composable
fun foo() {
    Group {
        Leaf()
    }
}
// CASE: composableReporting027
import androidx.compose.runtime.*;

@Composable
fun Leaf() {}

@Composable
fun Group(content: @Composable () -> Unit) { content() }

@Composable
fun foo() {
    Group {
        listOf(1,2,3).forEach {
            Leaf()
        }
    }
}
// CASE: composableReporting028
import androidx.compose.runtime.*;

fun foo(v: @Composable ()->Unit) {
    val myVariable: ()->Unit = v
    myVariable()
}
// CASE: composableReporting028_1
import androidx.compose.runtime.*;

fun foo(v: @Composable ()->Unit) {
    val myVariable: ()->Unit ${"= v"}
    myVariable()
}
// CASE: composableReporting030
import androidx.compose.runtime.*;

@Composable
fun foo() {
    val myVariable: @Composable ()->Unit = {};
    myVariable()
}
// CASE: composableReporting032
import androidx.compose.runtime.*;

@Composable
fun MyComposable(content: @Composable ()->Unit) { content() }

@Composable
fun Leaf() {}

@Composable
fun foo() {
    MyComposable { Leaf() }
}
// CASE: composableReporting033
import androidx.compose.runtime.*;

@Composable
fun MyComposable(content: @Composable ()->Unit) { content() }

@Composable
fun Leaf() {}

@Composable
fun foo() {
    MyComposable(content={ Leaf() })
}
// CASE: composableReporting034
import androidx.compose.runtime.*;

fun identity(f: ()->Unit): ()->Unit { return f; }

@Composable
fun test(f: @Composable ()->Unit) {
    val f2: @Composable ()->Unit = identity(f);
    f2()
}
// CASE: composableReporting034_1
import androidx.compose.runtime.*;

fun identity(f: ()->Unit): ()->Unit { return f; }

@Composable
fun test(f: @Composable ()->Unit) {
    val f2: @Composable ()->Unit ${"= identity (f)"};
    f2()
}
// CASE: composableReporting035
import androidx.compose.runtime.*

@Composable
fun Foo(x: String) {
    @Composable operator fun String.invoke() {}
    x()
}
// CASE: composableReporting039
import androidx.compose.runtime.*

fun composeInto(l: @Composable ()->Unit) { System.out.println(l) }

fun Foo() {
    composeInto {
        Baz()
    }
}

fun Bar() {
    Foo()
}
@Composable fun Baz() {}
// CASE: composableReporting041
import androidx.compose.runtime.*

typealias COMPOSABLE_UNIT_LAMBDA = @Composable () -> Unit

@Composable
fun ComposeWrapperComposable(content: COMPOSABLE_UNIT_LAMBDA) {
    MyComposeWrapper {
        content()
    }
}

@Composable fun MyComposeWrapper(content: COMPOSABLE_UNIT_LAMBDA) {
    print(content.hashCode())
}
// CASE: composableReporting043
import androidx.compose.runtime.*

@Composable
fun FancyButton() {}

fun Noise() {
    FancyButton()
}
// CASE: composableReporting044
import androidx.compose.runtime.*

typealias UNIT_LAMBDA = () -> Unit

@Composable
fun FancyButton() {}

@Composable
fun Noise() {
    FancyButton()
}
// CASE: composableReporting045
import androidx.compose.runtime.*;

@Composable
fun foo() {
    val bar = @Composable {}
    bar()
    System.out.println(bar)
}
// CASE: composableReporting048
import androidx.compose.runtime.*

   val lambda: @Composable (() -> Unit)? = null

   @Composable
   fun Foo() {
// Should fail as null cannot be coerced to non-null
       Bar(lambda)
       Bar(null)
       Bar {}
   }

   @Composable
   fun Bar(child: @Composable () -> Unit) {
       child()
   }
// CASE: composableReporting048_1
import androidx.compose.runtime.*

val lambda: @Composable (() -> Unit)? = null

@Composable
fun Foo() {
    Bar(lambda)
    Bar(null)
    Bar {}
}

@Composable
fun Bar(child: @Composable (() -> Unit)?) {
    child?.invoke()
}
// CASE: composableReporting048_2
import androidx.compose.runtime.*

val lambda: @Composable (() -> Unit)? = null

@Composable
fun Foo() {
    Bar()
    Bar(lambda)
    Bar(null)
    Bar {}
}

@Composable
fun Bar(child: @Composable (() -> Unit)? = null) {
    child?.invoke()
}
// CASE: composableReporting048_3
import androidx.compose.runtime.*

val lambda: @Composable (() -> Unit)? = null

@Composable
fun Foo() {
    Bar()
    Bar(lambda)
    Bar(null)
    Bar {}
}

@Composable
fun Bar(child: @Composable (() -> Unit)? = {}) {
    child?.invoke()
}
// CASE: composableReporting049
import androidx.compose.runtime.*
fun foo(@Composable bar: ()->Unit) {
    println(bar)
}
// CASE: composableReporting050
import androidx.compose.runtime.*;

val foo: Int @Composable get() = 123

fun App() {
    foo
}
// CASE: composableReporting050_1
import androidx.compose.runtime.*;

val foo: Int @Composable  get() = 123

@Composable
fun App() {
    println(foo)
}
// CASE: composableReporting051
import androidx.compose.runtime.*;

class A {
    @Composable val bar get() = 123
}

@Composable val A.bam get() = 123

fun App() {
    val a = A()
    a.bar
}
// CASE: composableReporting051_1
import androidx.compose.runtime.*;

class A {
    @Composable val bar get() = 123
}

@Composable val A.bam get() = 123

fun App() {
    val a = A()
    a.bam
}
// CASE: composableReporting051_2
import androidx.compose.runtime.*;

class A {
    val bar @Composable get() = 123
}

val A.bam @Composable get() = 123

@Composable
fun App() {
    val a = A()
    a.bar
    a.bam
    with(a) {
        bar
        bam
    }
}
// CASE: composableReporting052
import androidx.compose.runtime.*;

@Composable fun Foo() {}

val bam: Int get() {
    Foo()
    return 123
}
// CASE: composableReporting052_1
import androidx.compose.runtime.*;

@Composable fun Foo() {}

val bam: Int @Composable get() {
    Foo()
    return 123
}
// CASE: composableReporting053
import androidx.compose.runtime.*;

@Composable fun foo(): Int = 123

fun App() {
    val x = foo()
    print(x)
}
// CASE: composableReporting054
import androidx.compose.runtime.*;

@Composable fun Foo() {}

val y: Any get() =
remember { mutableStateOf(1) }

fun App() {
    val x = object {
      val a get() =
      remember { mutableStateOf(2) }
      val c @Composable get() = remember { mutableStateOf(4) }
      @Composable fun bar() { Foo() }
      fun foo() {
        Foo()
      }
    }
    class Bar {
      val b get() =
      remember { mutableStateOf(6) }
      val c @Composable get() = remember { mutableStateOf(7) }
    }
    fun Bam() {
        Foo()
    }
    @Composable fun Boo() {
        Foo()
    }
    print(x)
}
// CASE: composableReporting055
import androidx.compose.runtime.*;

@Composable fun Foo() {}

@Composable fun App() {
    val x = object {
      val a get() = remember { mutableStateOf(2) }
      val c @Composable get() = remember { mutableStateOf(4) }
      fun foo() {
        Foo()
      }
      @Composable fun bar() { Foo() }
    }
    class Bar {
      val b get() = remember { mutableStateOf(6) }
      val c @Composable get() = remember { mutableStateOf(7) }
    }
    fun Bam() {
        Foo()
    }
    @Composable fun Boo() {
        Foo()
    }
    print(x)
}
// CASE: composableReporting057
import androidx.compose.runtime.*;

@Composable fun App() {
    val x = object {
      val b = remember { mutableStateOf(3) }
    }
    val y = run {
        object {
          val b = remember { mutableStateOf(3) }
          val a = object {
            val b = remember { mutableStateOf(3) }
          }
        }
    }
    class Bar {
      val a = remember { mutableStateOf(5) }
    }
    print(x)
    print(y)
}
// CASE: composableTypes
import androidx.compose.runtime.Composable

class A
typealias B = () -> Unit

fun foo(vararg a: @Composable () -> Unit) {
    println(a)
}

fun bar(vararg s: @Composable String) {
    println(s)
}

fun Test() {
    val a: @Composable A = ${"A()"}
    val b: @Composable B ${"${"="}"} {}
    val c: @Composable () -> Unit = {}
    val s: @Composable String = ${"\"\""}

    println(a)
    println(b)
    println(c)
    println(s)
}
// CASE: composableValueOperatorK2
import androidx.compose.runtime.Composable
import kotlin.reflect.KProperty

class Foo
class FooDelegate {
    @Composable
    operator fun getValue(thisObj: Any?, property: KProperty<*>) {}
    @Composable
    operator fun setValue(thisObj: Any?, property: KProperty<*>, value: Any) {}
}
@Composable operator fun Foo.getValue(thisObj: Any?, property: KProperty<*>) {}
@Composable operator fun Foo.setValue(thisObj: Any?, property: KProperty<*>, value: Any) {}

fun nonComposable() {
    val fooValue = Foo()
    val foo by fooValue
    val fooDelegate by FooDelegate()
    var mutableFoo by fooValue
    val bar = Bar()

    println(foo)
    println(fooDelegate)
    println(bar.foo)

    mutableFoo = Unit
}

@Composable
fun TestComposable() {
    val fooValue = Foo()
    val foo by fooValue
    val fooDelegate by FooDelegate()
    val bar = Bar()

    println(foo)
    println(fooDelegate)
    println(bar.foo)
}

class Bar {
    val foo by Foo()

    @get:Composable
    val foo2 by Foo()
}
// CASE: disallowComposableCallPropagationWithInvoke
import androidx.compose.runtime.*
class Foo
@Composable inline fun a(block1: @DisallowComposableCalls () -> Foo): Foo {
    return block1()
}
@Composable inline fun b(block2: () -> Foo): Foo {
  return a { block2.invoke() }
}
@Composable inline fun c(block2: @DisallowComposableCalls () -> Foo): Foo {
  return a { block2.invoke() }
}
// CASE: disallowComposableCallPropagation
import androidx.compose.runtime.*
class Foo
@Composable inline fun a(block1: @DisallowComposableCalls () -> Foo): Foo {
    return block1()
}
@Composable inline fun b(block2: () -> Foo): Foo {
  return a { block2() }
}
@Composable inline fun c(block2: @DisallowComposableCalls () -> Foo): Foo {
  return a { block2() }
}
// CASE: errorInAnonymousFunctionPropertyInitializerForK2
import androidx.compose.runtime.Composable
@Composable fun ComposableFunction() {}
fun getMyClass(): Any {
    class MyClass {
        val property = fun() {
            ComposableFunction()  // invocation
        }
    }
    return MyClass()
}
// CASE: genericComposableInference1
import androidx.compose.runtime.Composable

fun <T> identity(value: T): T = value

// We should infer `ComposableFunction0<Unit>` for `T`
val cl = identity(@Composable {})
val l: () -> Unit = cl
// CASE: genericComposableInference2
import androidx.compose.runtime.Composable

@Composable fun A() {}
fun <T> identity(value: T): T = value

// Explicitly instantiate `T` with `ComposableFunction0<Unit>`
val cl = identity<@Composable () -> Unit> { A() }
val l: () -> Unit = cl
// CASE: genericComposableInference3
import androidx.compose.runtime.Composable

@Composable fun A() {}
fun <T> identity(value: T): T = value

// We should infer `T` as `ComposableFunction0<Unit>` from the context and then
// infer that the argument to `identity` is a composable lambda.
val cl: @Composable () -> Unit = identity { A() }
// CASE: genericComposableInference4
import androidx.compose.runtime.Composable

fun <T> identity(value: T): T = value

// We should infer `T` as `Function0<Unit>` from the context and
// reject the lambda which is explicitly typed as `ComposableFunction...`.
val cl: () -> Unit = identity(@Composable {})
// CASE: genericComposableInference5
import androidx.compose.runtime.Composable

fun <T> identity(value: T): T = value

// We should infer `Function0<Unit>` for `T`
val lambda = identity<() -> Unit>(@Composable {})
// CASE: nCfromC
import androidx.compose.runtime.*

fun NC() {}
@Composable fun C() { NC() }
// CASE: nothingAsAValidComposableFunctionBody
import androidx.compose.runtime.*

val test1: @Composable () -> Unit = TODO()

@Composable
fun Test2(): Unit = TODO()

@Composable
fun Wrapper(content: @Composable () -> Unit) = content()

@Composable
fun Test3() {
    Wrapper {
        TODO()
    }
}
// CASE: preventedCaptureOnInlineLambda
import androidx.compose.runtime.*

@Composable inline fun A(
    lambda: @DisallowComposableCalls () -> Unit
) { if (Math.random() > 0.5) lambda() }
@Composable fun B() {}

@Composable fun C() {
    A { B() }
}
// CASE: readOnlyComposablePropagation
import androidx.compose.runtime.*

@Composable @ReadOnlyComposable
fun readOnly(): Int = 10
val readonlyVal: Int
    @Composable @ReadOnlyComposable get() = 10

@Composable
fun normal(): Int = 10
val normalVal: Int
    @Composable get() = 10

@Composable
fun test1() {
    print(readOnly())
    print(readonlyVal)
}

@Composable @ReadOnlyComposable
fun test2() {
    print(readOnly())
    print(readonlyVal)
}

@Composable
fun test3() {
    print(readOnly())
    print(normal())
    print(readonlyVal)
    print(normalVal)
}

@Composable @ReadOnlyComposable
fun test4() {
    print(readOnly())
    print(normal())
    print(readonlyVal)
    print(normalVal)
}

val test5: Int
    @Composable
    get() {
        print(readOnly())
        print(readonlyVal)
        return 10
    }

val test6: Int
    @Composable @ReadOnlyComposable
    get() {
        print(readOnly())
        print(readonlyVal)
        return 10
    }

val test7: Int
    @Composable
    get() {
        print(readOnly())
        print(normal())
        print(readonlyVal)
        print(normalVal)
        return 10
    }

val test8: Int
    @Composable @ReadOnlyComposable
    get() {
        print(readOnly())
        print(normal())
        print(readonlyVal)
        print(normalVal)
        return 10
    }
// CASE: abstractComposablesWithDefaultParameters
import androidx.compose.runtime.Composable
abstract class A {
    @Composable abstract fun foo(x: Int = ${abstractDefaultParameter("0")})
}
// CASE: abstractComposablesWithoutDefaultParameters
import androidx.compose.runtime.Composable
abstract class A {
    @Composable abstract fun foo(x: Int)
}
// CASE: composableFunctionReferencesK2
import androidx.compose.runtime.Composable

@Composable fun A() {}

val aCallable: () -> Unit = ::A
val bCallable: @Composable () -> Unit = ::A
val cCallable = ::A

fun doSomething(fn: () -> Unit) { }

@Composable fun B(content: @Composable () -> Unit) {
    content()
    doSomething(::A)
    doSomething(aCallable)
    doSomething(bCallable)
    doSomething(cCallable)
    B(::A)
    B(aCallable)
    B(bCallable)
    B(cCallable)
}
// CASE: composableMainFun
import androidx.compose.runtime.Composable

@Composable fun main() {}
// CASE: composableMainFun_1
import androidx.compose.runtime.Composable

@Composable fun main(args: Array<String>) {
    print(args)
}
// CASE: composableMainFun_2
import androidx.compose.runtime.Composable

class Foo

@Composable fun main(foo: Foo) {
    print(foo)
}
// CASE: defaultInterfaceComposablesWithDefaultParameters
import androidx.compose.runtime.Composable
interface A {
    @Composable fun foo(x: Int = ${openDefaultParameter("0")}) {}
}
// CASE: inferenceOverComplexConstruct2
import androidx.compose.runtime.Composable
@Composable fun foo() { }
val composable: @Composable ()->Unit = if(true) { { } } else { { foo() } }
// CASE: interfaceComposablesWithDefaultParameters
import androidx.compose.runtime.Composable
interface A {
    @Composable fun foo(x: Int = ${abstractDefaultParameter("0")})
}
// CASE: interfaceComposablesWithoutDefaultParameters
import androidx.compose.runtime.Composable
interface A {
    @Composable fun foo(x: Int)
}
// CASE: internalComposablesWithDefaultParameters
import androidx.compose.runtime.Composable
internal abstract class A {
    @Composable open fun foo(x: Int = ${internalDefaultParameter("0")}) {}
    @Composable abstract fun bar(x: Int = ${internalDefaultParameter("0")})
}
// CASE: missingComposableOnOverride
import androidx.compose.runtime.Composable

interface Foo {
    @Composable
    fun composableFunction(param: Boolean): Boolean
    fun nonComposableFunction(param: Boolean): Boolean
    val nonComposableProperty: Boolean
}

object FakeFoo : Foo {
    override fun composableFunction(param: Boolean) = true
    @Composable override fun nonComposableFunction(param: Boolean) = true
    override val nonComposableProperty: Boolean @Composable get() = true
}

interface Bar {
    @Composable
    fun composableFunction(param: Boolean): Boolean
    @get:Composable val composableProperty: Boolean
    fun nonComposableFunction(param: Boolean): Boolean
    val nonComposableProperty: Boolean
}

object FakeBar : Bar {
    override fun composableFunction(param: Boolean) = true
    override val composableProperty: Boolean = true
    @Composable override fun nonComposableFunction(param: Boolean) = true
    override val nonComposableProperty: Boolean @Composable get() = true
}
// CASE: missingOverrideComposableLambda
import androidx.compose.runtime.Composable

class Impl : @Composable () -> Unit {
    ${"override fun invoke() {}"}
}
// CASE: multipleOverrideLambda
import androidx.compose.runtime.Composable

class Impl : () -> Unit, @Composable (Int) -> Unit {
    ${"@Composable override fun invoke() {}"}
    @Composable override fun invoke(p0: Int) {}
}
// CASE: nonComposableFunctionReferencesK2
import androidx.compose.runtime.Composable

fun A() {}

val aCallable: () -> Unit = ::A
val bCallable: @Composable () -> Unit = ::A
val cCallable = ::A

fun doSomething(fn: () -> Unit) { print(fn) }

@Composable fun B(content: @Composable () -> Unit) {
    content()
    doSomething(::A)
    doSomething(aCallable)
    doSomething(bCallable)
    doSomething(cCallable)
    B(::A)
    B(aCallable)
    B(bCallable)
    B(cCallable)
}
// CASE: openComposablesWithDefaultParameters
import androidx.compose.runtime.Composable
open class A {
    @Composable open fun foo(x: Int = ${openDefaultParameter("0")}) {}
}
// CASE: overrideComposableLambda
import androidx.compose.runtime.Composable

class Impl : @Composable () -> Unit {
    @Composable
    override fun invoke() {}
}
// CASE: overrideWithoutComposeAnnotation
import androidx.compose.runtime.Composable
interface Base {
    fun compose(content: () -> Unit)
}

class Impl : Base {
    override fun compose(content: @Composable () -> Unit) {}
}
// CASE: suspendComposable
import androidx.compose.runtime.Composable

@Composable suspend fun Foo() {}

fun acceptSuspend(fn: suspend () -> Unit) { print(fn) }
fun acceptComposableSuspend(fn: @Composable suspend () -> Unit) { print(fn.hashCode()) }

val foo: suspend () -> Unit = @Composable {}
val bar: suspend () -> Unit = {}
fun Test() {
    val composableLambda = @Composable {}
    acceptSuspend @Composable {}
    acceptComposableSuspend @Composable {}
    acceptComposableSuspend(composableLambda)
    acceptSuspend(@Composable suspend fun() { })
}
// CASE: transitiveOverrideComposableLambda
import androidx.compose.runtime.Composable

interface ComposableFunction : @Composable () -> Unit

class Impl : ComposableFunction {
    @Composable
    override fun invoke() {}
}
// CASE: wrongOverrideLambda
import androidx.compose.runtime.Composable

class Impl : () -> Unit {
    ${"@Composable override fun invoke() {}"}
}
// CASE: target_differentApplierInContainingFunction
import androidx.compose.runtime.*

@Composable @ComposableTarget("Ui") fun Ui() {}

interface View {
    fun setContent(content: @Composable () -> Unit) {}
}

@Composable
@ComposableTarget("NotUi")
fun Test(view: View) {
    view.setContent { Ui() }
}
// CASE: target_deserializeIndexedComposableInferredTargetConstraints
import androidx.compose.runtime.*

@Retention(AnnotationRetention.BINARY)
@ComposableTargetMarker(description = "A W Composable")
@Target(
    AnnotationTarget.FUNCTION,
    AnnotationTarget.TYPE,
)
annotation class WComposable

@Retention(AnnotationRetention.BINARY)
@ComposableTargetMarker(description = "An X Composable")
@Target(
    AnnotationTarget.FUNCTION,
    AnnotationTarget.TYPE,
)
annotation class XComposable

@Retention(AnnotationRetention.BINARY)
@ComposableTargetMarker(description = "A Y Composable")
@Target(
    AnnotationTarget.FUNCTION,
    AnnotationTarget.TYPE,
)
annotation class YComposable

@Retention(AnnotationRetention.BINARY)
@ComposableTargetMarker(description = "A Z Composable")
@Target(
    AnnotationTarget.FUNCTION,
    AnnotationTarget.TYPE,
)
annotation class ZComposable

@Composable @YComposable fun Y() { }

@Composable
fun CallContent(content: @Composable @WComposable @XComposable () -> Unit):
        @Composable @ComposableOpenTarget(1) @YComposable @ZComposable (
            content: @Composable @ComposableOpenTarget(1) @YComposable @ZComposable () -> Unit,
        ) -> Unit
{
    content()
    return {}
}
// CASE: target_deserializeIndexedComposableInferredTargetConstraints_1
import androidx.compose.runtime.*

@Composable
@ZComposable
fun WXInZ() {
    CallContent {}
}

@Composable
fun YInWX() {
    CallContent { Y() }
}
// CASE: target_deserializePositionalComposableInferredTargetConstraints
import androidx.compose.runtime.*

@Retention(AnnotationRetention.BINARY)
@ComposableTargetMarker(description = "A W Composable")
@Target(
    AnnotationTarget.FUNCTION,
    AnnotationTarget.TYPE,
)
annotation class WComposable

@Retention(AnnotationRetention.BINARY)
@ComposableTargetMarker(description = "An X Composable")
@Target(
    AnnotationTarget.FUNCTION,
    AnnotationTarget.TYPE,
)
annotation class XComposable

@Retention(AnnotationRetention.BINARY)
@ComposableTargetMarker(description = "A Y Composable")
@Target(
    AnnotationTarget.FUNCTION,
    AnnotationTarget.TYPE,
)
annotation class YComposable

@Retention(AnnotationRetention.BINARY)
@ComposableTargetMarker(description = "A Z Composable")
@Target(
    AnnotationTarget.FUNCTION,
    AnnotationTarget.TYPE,
)
annotation class ZComposable

@Composable @WComposable @XComposable fun WX() { }

@Composable
fun CallWX(content: @Composable @YComposable @ZComposable () -> Unit):
        @Composable @WComposable @XComposable (
            content: @Composable @YComposable @ZComposable () -> Unit,
        ) -> Unit
{
    WX()
    return {}
}
// CASE: target_deserializePositionalComposableInferredTargetConstraints_1
import androidx.compose.runtime.*

@Composable
@ZComposable
fun WXInZ() {
    CallWX {}
}

@Composable
fun WXInYZ() {
    CallWX { WX() }
}
// CASE: target_deserializeRepeatedComposableTarget
import androidx.compose.runtime.*

@Retention(AnnotationRetention.BINARY)
@ComposableTargetMarker(description = "A W Composable")
@Target(AnnotationTarget.FUNCTION)
annotation class WComposable

@Retention(AnnotationRetention.BINARY)
@ComposableTargetMarker(description = "An X Composable")
@Target(AnnotationTarget.FUNCTION)
annotation class XComposable

@Composable @WComposable @XComposable fun WX() { }

@Composable
fun CallWX() {
    WX()
}
// CASE: target_deserializeRepeatedComposableTarget_1
import androidx.compose.runtime.*

@Composable
@ComposableTarget("z")
fun WXInZ() {
    CallWX()
}
// CASE: target_differentWrapperTypes
import androidx.compose.runtime.*

@Retention(AnnotationRetention.BINARY)
@ComposableTargetMarker(description = "An N Composable")
@Target(
    AnnotationTarget.FILE,
    AnnotationTarget.FUNCTION,
    AnnotationTarget.PROPERTY_GETTER,
    AnnotationTarget.TYPE,
    AnnotationTarget.TYPE_PARAMETER,
)
annotation class NComposable()

@Retention(AnnotationRetention.BINARY)
@ComposableTargetMarker(description = "An M Composable")
@Target(
    AnnotationTarget.FILE,
    AnnotationTarget.FUNCTION,
    AnnotationTarget.PROPERTY_GETTER,
    AnnotationTarget.TYPE,
    AnnotationTarget.TYPE_PARAMETER,
)
annotation class MComposable()

@Composable @NComposable fun N() { }
@Composable @MComposable fun M() { }

@Composable fun NWrapper(content: @NComposable @Composable () -> Unit) {
     content()
}

@Composable fun MWrapper(content: @MComposable @Composable () -> Unit) {
     content()
}

@Composable fun T() {
    MWrapper {
        ${""}NWrapper${""} {
            ${""}N${""}()
        }
    }
}
// CASE: target_explicitTargetAnnotations
import androidx.compose.runtime.*

@Composable
@ComposableTarget("a")
fun A() {
  B()
}

@Composable
@ComposableTarget("a")
fun B() { }

@Composable
@ComposableTarget("a")
fun C() {
  B()
}
// CASE: target_fileScopeTargetConstraints
@file:ComposableTarget("Y")
@file:ComposableTarget("Z")

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposableTarget

@Composable @ComposableTarget("X") fun X() {}

@Composable
fun AssumesYZ() {
    X()
}
// CASE: target_fileScopeTargetDeclaration
@file:ComposableTarget("N")

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposableTarget

@Composable @ComposableTarget("N") fun N() {}
@Composable @ComposableTarget("M") fun M() {}

@Composable
fun AssumesN() {
    M()
}
// CASE: target_fileScopeTargetMarker
@file: NComposable

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposableTarget
import androidx.compose.runtime.ComposableTargetMarker

@Retention(AnnotationRetention.BINARY)
@ComposableTargetMarker(description = "An N Composable")
@Target(
    AnnotationTarget.FILE,
    AnnotationTarget.FUNCTION,
    AnnotationTarget.PROPERTY_GETTER,
    AnnotationTarget.TYPE,
    AnnotationTarget.TYPE_PARAMETER,
)
annotation class NComposable()

@Composable @ComposableTarget("M") fun M() {}

@Composable
fun AssumesN() {
    M()
}
// CASE: target_funInterfaceInference
import androidx.compose.runtime.*

@Composable
fun W(content: @Composable () -> Unit) { content() }

@Composable
@ComposableTarget("N")
fun N() {}

@Composable
@ComposableTarget("M")
fun M() {}

fun interface CustomComposable {
  @Composable
  fun call()
}

@Composable
fun OpenCustom(content: CustomComposable) {
  content.call()
}

@Composable
fun ClosedCustom(content: CustomComposable) {
  N()
  content.call()
}

@Composable
fun UseOpen() {
  N()
  OpenCustom {
    N()
  }
}

@Composable
fun UseClosed() {
  N()
  ClosedCustom {
    N()
  }
}

@Composable
fun OpenDisagree() {
  OpenCustom {
    N()
  }
  M()
}

@Composable
fun ClosedDisagree() {
  ClosedCustom {
    N()
    M()
  }
  M()
}
// CASE: target_genericDisagreement
import androidx.compose.runtime.*

@Composable
fun W(content: @Composable () -> Unit) { content() }

@Composable
@ComposableTarget("N")
fun N() {}

@Composable
@ComposableTarget("M")
fun M() {}

@Composable
fun T() {
    W {
        N()
    }
    W {
        ${""}M${""}()
    }
}
// CASE: target_indirectRecursiveCall
import androidx.compose.runtime.*

@Composable @ComposableTarget("N") fun N() { }

@Composable
fun T() {
  A(10) { N() }
}

@Composable
fun A(level: Int, content: @Composable () -> Unit) {
   if (level > 0) B(level - 1) { content() }
}

@Composable
fun B(level: Int, content: @Composable () -> Unit) {
  A(level) {
    content()
    B(level - 1) { content() }
  }
  N()
}
// CASE: target_inferBoundContainer
import androidx.compose.runtime.*

@Composable
fun Wrapper(content: @Composable ()->Unit) {
    N()
    content()
}

@Composable
fun A() {
  Wrapper {
      B()
  }
}

@Composable
fun B() {
   N()
}

@Composable
@ComposableTarget("N")
fun N() {}
// CASE: target_inferGenericContainer
import androidx.compose.runtime.*

@Composable
fun Wrapper(content: @Composable () -> Unit) {
    content()
}

@Composable
fun WI(content: @Composable () -> Unit) {
    Wrapper(content)
}

@Composable
fun ANW() {
  Wrapper {
      BN()
  }
}

@Composable
fun ANW_I() {
  WI {
    BN()
  }
}

@Composable
fun BN() {
   N()
}

@Composable
@ComposableTarget("N")
fun N() {}

@Composable
fun AMW() {
  Wrapper {
      BM()
  }
}

@Composable
fun AMW_I() {
  WI {
    BM()
  }
}

@Composable
fun BM() {
   M()
}

@Composable
@ComposableTarget("M")
fun M() {}
// CASE: target_inferredTargets
import androidx.compose.runtime.*

@Composable
fun A() {
  N()
}

@Composable
fun B() {
  N()
}

@Composable
fun C() {
  A()
  B()
}

@Composable
@ComposableTarget("N")
fun N() { }
// CASE: target_openOverrideAttributesInheritTarget
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposableTarget

@Composable @ComposableTarget("N") fun N() { }
@Composable @ComposableTarget("M") fun M() { }

abstract class Base {
  @Composable @ComposableTarget("N") abstract fun Compose()
}

class Invalid : Base() {
  @Composable override fun Compose() {
    M()
  }
}

class Valid : Base () {
  @Composable override fun Compose() {
    N()
  }
}
// CASE: target_openOverrideInferredToAgree
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposableTarget

@Composable @ComposableTarget("N") fun N() { }
@Composable @ComposableTarget("M") fun M() { }

abstract class Base {
  @Composable @ComposableTarget("N") abstract fun Compose()
}

class Invalid : Base() {
  @Composable override fun Compose() {
    N()
  }
}
// CASE: target_openOverrideTargetsMustAgree
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposableTarget

@Composable @ComposableTarget("N") fun N() { }
@Composable @ComposableTarget("M") fun M() { }

abstract class Base {
  @Composable @ComposableTarget("N") abstract fun Compose()
}

class Invalid : Base() {
  @Composable @ComposableTarget("M") override fun ${""}Compose${""}() { }
}

class Valid : Base () {
  @Composable override fun Compose() {
    N()
  }
}
// CASE: target_reportDisagreementFailure
import androidx.compose.runtime.*

@Composable
fun T() {
    N()
    M()
}

@Composable
@ComposableTarget("N")
fun N() {}

@Composable
@ComposableTarget("M")
fun M() {}
// CASE: target_reportExplicitFailure
import androidx.compose.runtime.*

@Composable
@ComposableTarget("N")
fun T() {
    M()
}

@Composable
@ComposableTarget("M")
fun M() {}
// CASE: target_reportFailureOnGenericAndQualifiedCalls
import androidx.compose.runtime.*

@Composable
@ComposableTarget("N")
fun T() {
    G<Int>()
    O.M()
}

@Composable
@ComposableTarget("M")
fun <X> G() {}

object O {
    @Composable
    @ComposableTarget("M")
    fun M() {}
}
// CASE: target_targetMarker
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposableTarget
import androidx.compose.runtime.ComposableTargetMarker

@Retention(AnnotationRetention.BINARY)
@ComposableTargetMarker(description = "N")
@Target(
    AnnotationTarget.FILE,
    AnnotationTarget.FUNCTION,
    AnnotationTarget.PROPERTY_GETTER,
    AnnotationTarget.TYPE,
    AnnotationTarget.TYPE_PARAMETER,
)
annotation class NComposable()

@Composable @ComposableTarget("M") fun M() {}

@Composable
@NComposable
fun AssumesN() {
    M()
}
// CASE: target_uiTextAndInvalid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposableTarget
import androidx.compose.foundation.text.BasicText

@Composable @ComposableTarget("N")
fun Invalid() { }

@Composable
fun UseText() {
   BasicText("Some text")
   Invalid()
}
// CASE: types_abstractClassTags
import androidx.compose.runtime.*

class Context
open class LinearLayout(val context: Context)

abstract class Foo {}

abstract class Bar(context: Context) : LinearLayout(context) {}

@Composable fun Test() {
    Foo()
    Bar()
}
// CASE: types_childrenNamedAndBodyDuplicate
import androidx.compose.runtime.*

@Composable fun A(content: @Composable () -> Unit) { content() }

@Composable fun Test() {
    A(content={}) { }
}
// CASE: types_children
import androidx.compose.runtime.*

@Composable fun ChildrenRequired2(content: @Composable () -> Unit) { content() }

@Composable fun ChildrenOptional3(content: @Composable () -> Unit = {}){ content() }

@Composable fun NoChildren2() {}

@Composable
fun MultiChildren(c: @Composable (x: Int) -> Unit = {}) { c(1) }

@Composable
fun MultiChildren(c: @Composable (x: Int, y: Int) -> Unit = { x, y ->println(x + y) }) { c(1,1) }
// CASE: types_children_1
$declarations

@Composable fun Test() {
    ChildrenRequired2 {}
    ChildrenRequired2()

    ChildrenOptional3 {}
    ChildrenOptional3()

    NoChildren2 {}
    NoChildren2()

    // This call is not ambiguous in K2. The call can only match the single
    // argument lambda - with an implicit `it`. The two argument version would
    // have required explicit lambda parameters.
    MultiChildren {}
    MultiChildren { x ->
        println(x)
    }
    MultiChildren { x, y ->
        println(x + y)
    }
    MultiChildren { x, y, z ->
        println(x + y + z)
    }
}
// CASE: types_dispatchAndExtensionReceiverLocal
import androidx.compose.runtime.*

class Foo {}

class Bam {
    @Composable operator fun Foo.invoke() {}
    @Composable operator fun invoke() {
        Foo()
    }
}
// CASE: types_dispatchAndExtensionReceiver
import androidx.compose.runtime.*

class Bam {
    inner class Foo {}
}

@Composable operator fun Bam.Foo.invoke() {}

@Composable fun test() {
    with(Bam()) {
        Foo()
    }
}
// CASE: types_dispatchInvoke
import androidx.compose.runtime.*

class Bam {
    @Composable fun Foo() {}
}

@Composable fun test() {
    with(Bam()) {
        Foo()
    }
}
// CASE: types_duplicateAttributes
import androidx.compose.runtime.*

data class Foo(val value: Int)

@Composable fun A(x: Foo) { println(x) }

@Composable fun Test() {
    val x = Foo(123)

    // NOTE: It's important that the diagnostic be only over the attribute key, so that
    // we don't make a large part of the elements red when the type is otherwise correct
    A(x=x, x=x)
}
// CASE: types_emptyAttributeValue
import androidx.compose.runtime.*

@Composable fun Foo(abc: Int, xyz: Int) {
    print(abc)
    print(xyz)
}

@Composable fun Test() {
    Foo(abc=)

    // NOTE(lmr): even though there is NO diagnostic here, there *is* a parse
    // error. This is intentional and done to mimic how kotlin handles function
    // calls with no value expression in a call parameter list (ie, `Foo(123,)`)
    Foo(abc=123, xyz=)
}
// CASE: types_errorAttributeValue
import androidx.compose.runtime.*

@Composable fun Foo(x: Int = 1) { print(x) }

@Composable fun Test() {
    Foo(
        x=someUnresolvedValue,
        y=someUnresolvedValue
    )
}
// CASE: types_extensionInvoke
import androidx.compose.runtime.*

class Foo {}
@Composable operator fun Foo.invoke() {}

@Composable fun test() {
    Foo()
}
// CASE: types_generics
import androidx.compose.runtime.*

class A { fun a() {} }
class B { fun b() {} }

@Composable fun <T> Bar(x: Int, value: T, f: (T) -> Unit) { println(value); println(f); println(x) }

@Composable fun Test() {

    val fa: (A) -> Unit = { it.a() }
    val fb: (B) -> Unit = { it.b() }

    Bar(x=1, value=A(), f={ it.a() })
    Bar(x=1, value=B(), f={ it.b() })
    Bar(x=1, value=A(), f=fa)
    Bar(x=1, value=B(), f=fb)
    Bar(x=1, value=B(), f={ it.a() })
    Bar(x=1, value=A(), f={ it.b() })
    Bar(
      x=1,
      value=A(),
      f=<!${"ARGUMENT_TYPE_MISMATCH"}!>fb
    )
    Bar(
      x=1,
      value=B(),
      f=<!${"ARGUMENT_TYPE_MISMATCH"}!>fa
    )
}
// CASE: types_implicitlyPassedReceiverScope1
import androidx.compose.runtime.*

@Composable
fun Int.Foo(content: @Composable Int.() -> Unit) {
    content()
}
// CASE: types_implicitlyPassedReceiverScope2
import androidx.compose.runtime.*

@Composable
fun Int.Foo(content: @Composable Int.(foo: String) -> Unit) {
    content()
}

@Composable
fun Bar(content: @Composable Int.() -> Unit) {
    content()
}
// CASE: types_mismatchedAttributes
import androidx.compose.runtime.*

open class A {}
class B : A() {}

@Composable fun Foo(x: A = A(), y: A = B(), z: B = B()) {
    print(x)
    print(y)
    print(z)
}

@Composable fun Test() {
    Foo(
        x=A(),
        y=A(),
        z=<!${"ARGUMENT_TYPE_MISMATCH"}!>A()
    )
    Foo(
        x=B(),
        y=B(),
        z=B()
    )
    Foo(
        x=<!${"ARGUMENT_TYPE_MISMATCH"}!>1,
        y=<!${"ARGUMENT_TYPE_MISMATCH"}!>1,
        z=<!${"ARGUMENT_TYPE_MISMATCH"}!>1
    )
}
// CASE: types_resolutionInsideWhenExpression
import androidx.compose.runtime.*

@Composable fun TextView(text: String) { print(text) }

@Composable fun doSomething(foo: Boolean) {
    when (foo) {
        true -> TextView(text="Started...")
        false -> TextView(text="Continue...")
    }
}
// CASE: types_smartCastsAndPunning
import androidx.compose.runtime.*

@Composable
fun Foo(bar: String) { print(bar) }

@Composable
fun test(bar: String?) {
    Foo(<!${"ARGUMENT_TYPE_MISMATCH"}!>bar)
    if (bar != null) {
        Foo(bar)
        Foo(bar=bar)
    }
}
// CASE: types_unresolvedAttributeValueResolvedTarget
import androidx.compose.runtime.*

@Composable fun Fam(bar: Int, x: Int) {
    print(bar)
    print(x)
}

@Composable fun Test() {
    Fam(
      bar=undefined,
      x=1
    )
    Fam(
      bar=1,
      x=undefined
    )
    Fam(
      bar,
      x
    )

    Fam(
      bar=<!${"ARGUMENT_TYPE_MISMATCH"}!>"",
      x=<!${"ARGUMENT_TYPE_MISMATCH"}!>""
    )
}
// CASE: types_unresolvedQualifiedTag
import androidx.compose.runtime.*

object MyNamespace {
    @Composable fun Bar(content: @Composable () -> Unit = {}) {
        content()
    }

    var Baz = @Composable { }

    var someString = ""
    class NonComponent {}
}

class Boo {
    @Composable fun Wat() { }
}

@Composable fun Test() {

    MyNamespace.Bar()
    MyNamespace.Baz()
    MyNamespace.Qoo()
    MyNamespace.someString()
    MyNamespace.NonComponent()
    MyNamespace.Bar {}
    MyNamespace.Baz {}

    val obj = Boo()
    Boo.Wat()
    obj.Wat()

    MyNamespace.Bam()
    SomethingThatDoesntExist.Foo()

    obj.Wat {
    }

    MyNamespace.Qoo {
    }

    MyNamespace.<!${"FUNCTION_EXPECTED"}!>someString {
    }

    SomethingThatDoesntExist.Foo {
    }

    MyNamespace.NonComponent {}

    MyNamespace.Bam {}

}
// CASE: types_usedParameters
import androidx.compose.runtime.*

@Composable fun Foo(x: Int, composeItem: @Composable () -> Unit = {}) {
    println(x)
    print(composeItem == {})
}

@Composable fun test(
    content: @Composable () -> Unit,
    value: Int,
    x: Int,
    content2: @Composable () -> Unit,
    value2: Int
) {
    Foo(123) {
        // named argument
        Foo(x=value)

        // indexed argument
        Foo(x)

        // tag
        content()
    }
    Foo(x=123, composeItem={
        val abc = 123

        // attribute value
        Foo(x=abc)

        // attribute value
        Foo(x=value2)

        // tag
        content2()
    })
}
// CASE: catching_001
import androidx.compose.runtime.*;

@Composable fun foo() { }

@Composable fun bar() {
    runCatching { foo() }
}
// CASE: catching_002
import androidx.compose.runtime.*;

fun foo() { }

@Composable fun bar() {
    runCatching { foo() }
}
// CASE: catching_003
import androidx.compose.runtime.*;

@Composable fun foo() { }

@Composable fun bar() {
    runCatching {
        (1..10).forEach { foo() }
    }
}
// CASE: catching_004
import androidx.compose.runtime.*
var globalContent = @Composable {}
fun setContent(content: @Composable () -> Unit) {
    globalContent = content
}
@Composable fun A() {}

fun test() {
    runCatching {
        setContent {
            A()
        }
    }
}
// CASE: catching_005
import androidx.compose.runtime.*
@Composable fun A() {}

@Composable
fun test() {
    runCatching {
        object {
            init { A() }
        }
    }
}
// CASE: catching_006
import androidx.compose.runtime.*
@Composable fun A() {}

@Composable
fun test() {
    runCatching {
        object {
            val x = A()
        }
    }
}
// CASE: catching_007
import androidx.compose.runtime.*

@Composable
fun test() {
    runCatching {
        val x by remember { lazy { 0 } }
        print(x)
    }
}
// CASE: catching_008
import androidx.compose.runtime.*
@Composable fun A() {}

@Composable
fun test() {
    runCatching {
        object {
            val x: Int
                @Composable get() = remember { 0 }
        }
    }
}
// CASE: catching_009
import androidx.compose.runtime.*
@Composable fun A() {}

@Composable
fun test() {
    runCatching {
        class C {
            init { A() }
        }
    }
}
// CASE: catching_010
import androidx.compose.runtime.*
@Composable fun A() {}

@Composable
fun test() {
    runCatching {
        @Composable fun B() {
            A()
        }
    }
}
// CASE: try_001
import androidx.compose.runtime.*;

@Composable fun foo() { }

@Composable fun bar() {
    try {
        foo()
    } catch(e: Exception) {
    }
}
// CASE: try_002
import androidx.compose.runtime.*;

fun foo() { }

@Composable fun bar() {
    try {
        foo()
    } catch(e: Exception) {
    }
}
// CASE: try_003
import androidx.compose.runtime.*;

@Composable fun foo() { }

@Composable fun bar() {
    try {
    } catch(e: Exception) {
        foo()
    } finally {
        foo()
    }
}
// CASE: try_004
import androidx.compose.runtime.*;

@Composable fun foo() { }

@Composable fun bar() {
    try {
        (1..10).forEach { foo() }
    } catch(e: Exception) {
    }
}
// CASE: try_005
import androidx.compose.runtime.*
var globalContent = @Composable {}
fun setContent(content: @Composable () -> Unit) {
    globalContent = content
}
@Composable fun A() {}

fun test() {
    try {
        setContent {
            A()
        }
    } finally {
        print("done")
    }
}
// CASE: try_006
import androidx.compose.runtime.*
@Composable fun A() {}

@Composable
fun test() {
    try {
        object {
            init { A() }
        }
    } finally {}
}
// CASE: try_007
import androidx.compose.runtime.*
@Composable fun A() {}

@Composable
fun test() {
    try {
        object {
            val x = A()
        }
    } finally {}
}
// CASE: try_008
import androidx.compose.runtime.*

@Composable
fun test() {
    try {
        val x by remember { lazy { 0 } }
        print(x)
    } finally {}
}
// CASE: try_009
import androidx.compose.runtime.*
@Composable fun A() {}

@Composable
fun test() {
    try {
        object {
            val x: Int
                @Composable get() = remember { 0 }
        }
    } finally {}
}
// CASE: try_010
import androidx.compose.runtime.*
@Composable fun A() {}

@Composable
fun test() {
    try {
        class C {
            init { A() }
        }
    } finally {}
}
// CASE: try_011
import androidx.compose.runtime.*
@Composable fun A() {}

@Composable
fun test() {
    try {
        @Composable fun B() {
            A()
        }
    } finally {}
}
// CASE: keyWithoutKey
import androidx.compose.runtime.*
@Composable fun C() {}
fun f() { for (i in 1..2) key { } }
@Composable fun a() { key { C() } }
// CASE: aliasOfOtherType
import androidx.compose.runtime.*
@Composable fun C() {}
typealias T = @Composable Int
fun f(t: T) {}
// CASE: initializerOfObject
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable fun f() { val x = object { init { C() } } }
// CASE: propertyOfObject
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable fun f() { val x = object { val y = C() }; class L { init { C() } } }
// CASE: anonymousFunction
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable fun f() { val g = fun() { C() }; g() }
// CASE: inlineAnonymousFunction
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable fun f() { listOf(1).forEach(fun(i: Int) { C() }) }
// CASE: tryAroundForEach
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable fun f() { try { listOf(1).forEach { C() } } finally { C() } }
// CASE: catchAndFinally
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable fun f() { try { } catch (e: Exception) { C() } finally { C() } }
// CASE: lambdaInTry
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable fun f() { try { val l = @Composable { C() }; l } finally { } }
// CASE: callInReadOnly
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable @ReadOnlyComposable fun f(): Int { listOf(1).forEach { C() }; return 1 }
// CASE: runCatching
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable fun f() { runCatching { C() } }
// CASE: memberMain
import androidx.compose.runtime.*
@Composable fun C() {}
class A { @Composable fun main() { C() } }
// CASE: lazyDelegate
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable fun f() { val x by lazy { C(); 5 }; x }
// CASE: argumentOfSuper
import androidx.compose.runtime.*
@Composable fun C() {}
open class B(x: Unit); @Composable fun f() { object : B(C()) {} }
// CASE: topLevelValue
import androidx.compose.runtime.*
@Composable fun C() {}
val v = C()
// CASE: defaultOfConstructor
import androidx.compose.runtime.*
@Composable fun C() {}
class A(val x: Unit = C())
// CASE: defaultOfLocal
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable fun f(x: Unit = C()) { fun g(y: Unit = C()) {} }
// CASE: callOfParameter
import androidx.compose.runtime.*
@Composable fun C() {}
fun f(l: @Composable () -> Unit) { l() }
// CASE: invokeOfParameter
import androidx.compose.runtime.*
@Composable fun C() {}
fun f(l: @Composable () -> Unit) { l.invoke() }
// CASE: composableAsPlain
import androidx.compose.runtime.*
@Composable fun C() {}
fun f(l: () -> Unit) {}
fun g(l: @Composable () -> Unit) { f(l) }
// CASE: plainAsComposable
import androidx.compose.runtime.*
@Composable fun C() {}
fun f(l: @Composable () -> Unit) {}
fun g(l: () -> Unit) { f(l) }
// CASE: plainValueAsComposable
import androidx.compose.runtime.*
@Composable fun C() {}
fun f(l: @Composable () -> Unit) {}
@Composable fun g() { val l = { C() }; f(l) }
// CASE: mainByJvmName
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable @JvmName("main") fun other() { C() }
// CASE: remember
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable fun g() { remember { C() } }
// CASE: synchronized
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable fun f() { synchronized(5) { C() } }
// CASE: runCatchingAroundMap
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable fun f() { kotlin.runCatching { listOf(1).map { C() } } }
// CASE: runCatchingOfValue
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable fun f() { 5.runCatching { C() } }
// CASE: crossinlineInSilent
import androidx.compose.runtime.*
@Composable fun C() {}
inline fun p(b: @DisallowComposableCalls () -> Unit) { b() }
inline fun q(crossinline c: () -> Unit) { p { val r = { c() }; r() } }
// CASE: buildList
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable fun f() { buildList { C(); add(1) } }
// CASE: suspendFunction
import androidx.compose.runtime.*
@Composable fun C() {}
suspend fun f() { C() }
// CASE: suspendLambda
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable fun f() { val l: suspend () -> Unit = { C() } }
// CASE: launchedEffect
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable fun f() { LaunchedEffect(1) { C() } }
// CASE: overrideWithout
import androidx.compose.runtime.*
@Composable fun C() {}
abstract class P { abstract @Composable fun x() }
class Q : P() { override fun x() {} }
// CASE: mainOfArray
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable fun Array<String>.main() { C() }
// CASE: composableVar
import androidx.compose.runtime.*
@Composable fun C() {}
var z: Int @Composable get() = 5
 set(v) {}
// CASE: passedOnToSilent
import androidx.compose.runtime.*
@Composable fun C() {}
inline fun p(@Suppress("X") b: @DisallowComposableCalls () -> Unit) { b() }
inline fun q(c: () -> Unit) { p { c() } }
// CASE: passedOnDeeper
import androidx.compose.runtime.*
@Composable fun C() {}
inline fun p(b: @DisallowComposableCalls () -> Unit) { b() }
inline fun r(b: () -> Unit) { b() }
inline fun q(c: () -> Unit) { p { r { c() } } }
// CASE: plainGetterOverride
import androidx.compose.runtime.*
@Composable fun C() {}
interface I { val x: Int @Composable get }
class K : I { override val x: Int get() = 5 }
// CASE: valueOfOtherType
import androidx.compose.runtime.*
@Composable fun C() {}
val x: @Composable Int = 5
// CASE: argumentOfOtherType
import androidx.compose.runtime.*
@Composable fun C() {}
fun q(l: List<@Composable String>) {}
// CASE: crossinlineKeptInSilent
import androidx.compose.runtime.*
@Composable fun C() {}
@Composable inline fun named(x: Int, crossinline f: () -> String = { "nm" }): String = remember(x) { "a" + f() }
inline fun p(crossinline b: @DisallowComposableCalls () -> Unit) { b() }
inline fun q(crossinline c: () -> Unit) { p { c() } }
inline fun o(b: @DisallowComposableCalls () -> Unit) { b() }
inline fun r(crossinline b: () -> Unit) { b() }
inline fun t(crossinline c: () -> Unit) { o { r { c() } } }
@Composable fun f() { named(1); named(2) { "b" }; q { }; t { } }
// CASE: noinlineInSilent
import androidx.compose.runtime.*
@Composable fun C() {}
inline fun p(b: @DisallowComposableCalls () -> Unit) { b() }
inline fun q(noinline c: () -> Unit) { p { c() } }
// CASE: noinlineInSilentOfComposable
import androidx.compose.runtime.*
@Composable fun C() {}
inline fun p(b: @DisallowComposableCalls () -> Unit) { b() }
@Composable inline fun q(noinline c: () -> Unit) { p { c() } }
