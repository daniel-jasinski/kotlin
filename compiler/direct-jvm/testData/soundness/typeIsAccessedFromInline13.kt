// K2: 'private-in-file' type 'K' is accessed from 'internal' inline declaration.
private interface K
class C { internal inline fun g() { object : K {} } }
