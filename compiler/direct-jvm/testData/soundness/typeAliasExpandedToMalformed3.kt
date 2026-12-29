// K2: type alias expanded to malformed type 'List<out A<Nothing>>'.
typealias A<T> = Array<T>
typealias X = List<out A<Nothing>>
