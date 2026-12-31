package forms.metaI
class A { class B }; class X { class A { fun f(): A.B? = null }; interface A2 : I<A.B> }
interface I<T>
