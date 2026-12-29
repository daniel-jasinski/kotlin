// K2: argument type mismatch: actual type is 'Out<CapturedType(*)#1>', but 'Out<CapturedType(*)#2>' was expected.
interface Out<out T> { val arg: T }
abstract class Foo<out R> { fun bar(arg: @UnsafeVariance R) {} }
interface Mapper<out E> { fun get(): E }
interface Impl<out I, F : Foo<Out<I>>> : Mapper<F>
fun t(m: Impl<*, *>, o: Out<*>) { m.get().bar(o) }
