// K2: this class can only be used as an annotation.
annotation class A
@OptIn(markerClass = [OptIn::class]) fun f() {}
