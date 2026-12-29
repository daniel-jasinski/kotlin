// K2: property in interface cannot have a backing field.
interface B { var b: Boolean
  get() = true }
class C : B { override var b = false }
