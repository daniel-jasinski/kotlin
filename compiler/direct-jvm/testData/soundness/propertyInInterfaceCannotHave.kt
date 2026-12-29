// K2: property in interface cannot have a backing field.
interface A { var b: Boolean
  get() = true
  set(value) {} }
interface B : A { override var b: Boolean
  set(value) {} }
