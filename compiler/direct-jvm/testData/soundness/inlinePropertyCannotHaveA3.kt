// K2: inline property cannot have a backing field.
inline var x: Int
 get() = 1
 set(v) { field = v }
