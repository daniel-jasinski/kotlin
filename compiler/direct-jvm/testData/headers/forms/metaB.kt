package forms.metaB
class Content { class Meta }
class Resource { class Content; val m: Content.Meta? = null; fun f(): Content = Content() }
