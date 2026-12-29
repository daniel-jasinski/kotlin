// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
class C { val x: String?; init { x = "O" }; val w = x.length }
