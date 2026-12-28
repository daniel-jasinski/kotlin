package sample.rejected
class Cell<T> private constructor(val item: T, val n: Int) {
    constructor(item: T) : this(item, "x")
}
