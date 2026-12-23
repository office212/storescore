package java.text
object Normalizer {
    enum class Form { NFC, NFD, NFKC, NFKD }
    fun normalize(text: CharSequence, form: Form): String = com.storescore.web.js.normalize(text.toString(), form.name)
}
