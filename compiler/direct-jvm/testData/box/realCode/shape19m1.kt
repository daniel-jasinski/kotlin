// FILE: a.kt
class FC : MD() { override fun getModality() = Modality.ABSTRACT; override fun getName() = Name.special("a"); fun x() = modality; override fun getCompanionObjectDescriptor() = null }
enum class Modality { ABSTRACT }
class Name { companion object { fun special(x: String) = Name() } }
// FILE: MD.java
public abstract class MD { public abstract Modality getModality(); public abstract Name getName(); public abstract String getCompanionObjectDescriptor(); }
// FILE: box.kt
fun box() = "OK"
