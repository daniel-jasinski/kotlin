package forms.metaC
class Content { class Meta { class Deep } }
class Resource { class Content { class Meta }; val m: Content.Meta.Deep? = null }
