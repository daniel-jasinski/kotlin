// K2: classes cannot have explicit 'java.lang.Record' supertype.
class A : Record() { override fun toString() = ""; override fun hashCode() = 1; override fun equals(other: Any?) = false }
