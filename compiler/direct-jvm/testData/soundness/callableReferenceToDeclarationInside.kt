// K2: callable reference to 'private-in-class' declaration 'id' inside 'internal' inline declaration.
private inline fun id(x: String) = x
internal inline fun box() = ::id.let { it("K") }
