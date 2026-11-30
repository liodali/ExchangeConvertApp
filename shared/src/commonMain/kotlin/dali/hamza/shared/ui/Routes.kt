package dali.hamza.shared.ui

/**
 * Stable shared route IDs used by navigation, widgets and platform integrations.
 *
 * Keep existing values unchanged when adopting Option C: persisted/deep-link
 * callers must not need to know how a screen is presented in the new shell.
 */
object Routes {
    const val HOME = "home"
    const val HISTORY = "history"
    const val ACCOUNT = "account"
    const val CONVERTER = "converter"
    const val FULL_CONVERTER = "full-converter"
    const val RATE_ALERTS = "rate-alerts"
    const val METALS = "metals"
    const val WIDGETS = "widgets"
    const val FAQ = "faq"
    const val SUPPORT = "support"
    const val CONTACT = "contact"
    const val FEEDBACK = "feedback"
    const val CHAT = "chat"
    const val TERMS = "terms"
    const val PRIVACY = "privacy"
    const val ABOUT = "about"

    /** Reserved for Option C; not registered in the current NavHost yet. */
    const val RATES = "rates"

    /**
     * Current shell destinations, deliberately unchanged during the foundation
     * step. The Option C contract does not switch the live UI to four tabs.
     */
    val topLevel = setOf(HOME, HISTORY, ACCOUNT)
}
