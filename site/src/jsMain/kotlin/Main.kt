// The page's behaviour: Carbon's web components, the language, the display that can be tried and the
// receipt. Everything else is plain HTML.
import kotlin.js.Date
import kotlinx.browser.document
import kotlinx.browser.localStorage
import kotlinx.browser.window
import org.w3c.dom.Element
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLSelectElement
import org.w3c.dom.asList
import org.w3c.dom.url.URLSearchParams

external fun require(module: String): dynamic

fun id(name: String) = document.getElementById(name) as HTMLElement

private const val STORE = "grand-marquis-trip-language"
private val englishTitle = document.title
private val english = mutableMapOf<Element, String>()
private var language = "en"

private fun match(tag: String) = if (tag.startsWith("zh", ignoreCase = true)) "zh-CN" else "en"
private fun said() = if (language == "en") inEnglish else inChinese

/** Null too where the browser keeps nothing. */
private fun stored(): String? = try { localStorage.getItem(STORE) } catch (_: Throwable) { null }
private fun store(value: String) { try { localStorage.setItem(STORE, value) } catch (_: Throwable) { /* For this visit only, then. */ } }

private fun speak(to: String) {
    language = to
    document.documentElement!!.setAttribute("lang", to)
    document.title = if (to == "en") englishTitle else chinese.getValue("page.title")
    for (e in document.querySelectorAll("[data-i18n]").asList().map { it as Element }) {
        val was = english.getOrPut(e) { e.textContent!!.trim() }
        e.textContent = if (to == "en") was else chinese.getValue(e.getAttribute("data-i18n")!!)
    }
    for (e in document.querySelectorAll("[data-i18n-label]").asList().map { it as Element }) {
        val was = english.getOrPut(e) { e.getAttribute("aria-label")!! }
        e.setAttribute("aria-label", if (to == "en") was else chinese.getValue(e.getAttribute("data-i18n-label")!!))
    }
    id("manual").setAttribute("href", "https://github.com/Bill092738/grand-marquis-trip/blob/main/docs/MANUAL${if (to == "en") "" else ".zh"}.md")
    id("author").setAttribute("href", "https://bill092738.github.io/${if (to == "en") "" else "zh/"}")
}

fun main() {
    require("@fontsource/ibm-plex-sans/latin-400.css")
    require("@fontsource/ibm-plex-sans/latin-600.css")
    require("./styles.scss")
    // One element each. The index of the package would bring all of them.
    require("@carbon/web-components/es/components/button/button.js")
    require("@carbon/web-components/es/components/link/link.js")
    require("@carbon/web-components/es/components/skip-to-content/skip-to-content.js")
    require("@carbon/web-components/es/components/tile/tile.js")
    require("@carbon/web-components/es/components/ui-shell/header.js")
    require("@carbon/web-components/es/components/ui-shell/header-name.js")
    require("@carbon/web-components/es/components/ui-shell/header-nav.js")
    require("@carbon/web-components/es/components/ui-shell/header-nav-item.js")

    speak(match(URLSearchParams(window.location.search).get("lang") ?: stored() ?: window.navigator.language))

    // Until a drive on the display has ended, that of someone else.
    var drive = Drive().apply { repeat(2834) { step() } }
    var at = Date()
    fun print() = printSlip(drive, at, language, said())
    val display = Display(::said) { ended ->
        drive = ended
        at = Date()
        print()
        id("slip-yours").hidden = false
    }
    print()

    val list = id("language") as HTMLSelectElement
    list.value = language
    list.onchange = {
        store(list.value)
        speak(match(list.value))
        display.show()
        print()
    }
}
