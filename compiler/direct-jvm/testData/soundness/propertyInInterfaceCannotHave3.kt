// K2: property in interface cannot have a backing field.
interface B { var b: Boolean
  set(value) {} }
class C : B { override var b = false }
