// K2: delegation cannot be used in interfaces.
interface I; class C : I
interface A : I by C()
