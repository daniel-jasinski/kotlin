// K2: cannot access 'annotation class A : Annotation': it is private in 'C'.
class C { private annotation class A }
@C.A fun f() {}
