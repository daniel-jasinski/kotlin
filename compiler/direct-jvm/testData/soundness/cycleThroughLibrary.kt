// K2: cycle in supertypes and/or containing declarations detected.
// MODULE: lib
// FILE: lib.kt
interface Base
interface Middle : Base
// MODULE: main(lib)
// FILE: main.kt
interface Base : Middle
