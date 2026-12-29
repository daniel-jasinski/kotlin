// K2: type parameter 'T' is declared as 'out' but occurs in 'invariant' position in type 'O.Data<T (of class O<out T>)>'.
class O<out T> { interface Data<T>; fun f(): Data<T> = TODO() }
