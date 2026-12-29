// K2: type checking has run into a recursive problem. Easiest workaround: specify the types of your declarations explicitly.
tailrec fun f(n: Int) = if (n == 0) 1 else f(n - 1)
