// K2: bound callable reference cannot be created on receiver of nullable type 'N'.
typealias N = String?
val a = N::length
