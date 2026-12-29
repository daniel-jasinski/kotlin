// K2: type alias expanded to malformed type 'List<A<Nothing>>'.
typealias A<T> = Array<T>
typealias X = List<A<Nothing>>
