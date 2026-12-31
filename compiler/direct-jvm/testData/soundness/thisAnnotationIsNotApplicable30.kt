// K2: this annotation is not applicable to target 'type usage'. Applicable targets: class, annotation class, proper
class O { annotation class J(val i: Int = 1) }
class C(@O.J val x: Int, @param:O.J val y: Int, @field:O.J val z: Int) { fun g(@O.J x: Int) {} ; val x2: @O.J Int = 1 }
