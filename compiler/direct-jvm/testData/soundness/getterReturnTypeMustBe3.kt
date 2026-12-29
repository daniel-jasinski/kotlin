// K2: getter return type must be equal to the type of the property, i.e. 'B<*>'.
class B<T>(val v: T); class A { val x: B<*> get(): B<out Any?> = B(1) }
