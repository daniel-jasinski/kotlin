// K2: condition type mismatch: inferred type is 'String?' but 'Boolean' was expected.
fun foo(p: String?): Int { return 1; if (p) {}; foo(1) }
