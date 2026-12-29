// K2: delegated properties cannot have explicit backing field declarations.
class C { val a: Any by lazy { 1 }
 field = 1 }
