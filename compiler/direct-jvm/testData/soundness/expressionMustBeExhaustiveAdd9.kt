// K2: 'when' expression must be exhaustive. Add the 'false' branch or an 'else' branch.
fun x(): Boolean { return true }
public fun foo(p: String?): Int {
    loop@ while (true) {
        when (x()) {
            true -> p!!.length
        }
    }
    p.length
    return 1
}
