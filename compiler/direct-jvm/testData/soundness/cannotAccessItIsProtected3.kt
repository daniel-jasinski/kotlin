// K2: cannot access 'y': it is protected in 'B'.
open class B { open var y = 1
 protected set }
class D : B() { fun t(x: B) { if (x is D) x.y = 2 }; fun u(x: D) { x.y = 3 }; fun v() { y = 4; this.y = 5 } }
