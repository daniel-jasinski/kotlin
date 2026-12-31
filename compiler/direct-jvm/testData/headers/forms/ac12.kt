package forms.ac12
annotation class A(val k: kotlin.reflect.KClass<*>)
@A(Array<String>::class) class B
@A(Array<IntArray>::class) class C
