// K2: variable 'y' must be initialized.
fun f(s: String?): Int { do { val y = run { if (s == null) continue; 1 } } while (y > 2 && s != null); return 1 }
