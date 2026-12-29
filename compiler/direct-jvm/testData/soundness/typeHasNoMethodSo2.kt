// K2: type 'P' has no method 'getValue(String, KProperty1<*, *>)', so it cannot serve as a delegate.
import kotlin.reflect.KProperty
class P { operator fun provideDelegate(t: String, p: KProperty<*>) = lazy { 1 } }
val String.b by P()
