// K2: cannot check for instance of erased type 'C<T (of class G<T>)>'.
class G<T> { fun f(x: Any): Boolean { class C; return x is C } }
