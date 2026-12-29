// K2: this class can only be used as an annotation.
@RequiresOptIn annotation class A
@OptIn(RequiresOptIn::class) fun f() {}
