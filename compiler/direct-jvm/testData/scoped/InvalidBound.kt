package sample.rejected
class Cell<T : Any>(val value: T)
fun invalid(value: String?) = Cell(value)
