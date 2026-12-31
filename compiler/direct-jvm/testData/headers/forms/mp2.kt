package forms.mp2
interface Tools; class ST : Tools
fun tools(): Tools = ST()
fun mcp(tools: Tools = tools()) = tools
class M(private val tools: Tools = tools()) { fun f() = tools }
