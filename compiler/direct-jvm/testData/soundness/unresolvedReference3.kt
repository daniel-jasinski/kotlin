// K2: unresolved reference 'Meta'.
class Content { object Meta { val x = 1 } }
class Resource { class Content { val m = Content.Meta.x } }
