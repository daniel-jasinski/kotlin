// OPTIONS: -Xexpect-actual-classes -Xsuppress-version-warnings -Xreport-all-warnings -Xrender-internal-diagnostic-names -Xdont-warn-on-error-suppression -Xskip-prerelease-check -Xskip-metadata-version-check -Xwarning-level=DEPRECATION:disabled -Xexplicit-api=warning -Xreturn-value-checker=check -Xstrict-equality-for-structural-classes -Xcontext-parameters -Xwhen-guards -Xmulti-dollar-interpolation -Xnon-local-break-continue -Xannotation-default-target=param-property -Xjsr305=strict -Xno-receiver-assertions
// ACCEPTED: only warnings
class A(val x: Int)
class B
context(a: A) fun f(x: Any) = when (x) { is Int if x > a.x -> "more"; else -> $$"$other" }
@Deprecated("") fun g() = 1
fun h() { g(); context(A(1)) { f(1.let { return }) } }
fun same(a: List<Int>, b: List<Int>) = a == b
