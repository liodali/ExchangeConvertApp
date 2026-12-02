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

    /** Option C Rates root — the dedicated browsing/comparison screen. */
    const val RATES = "rates"

    /**
     * Roots of the Option C shell, in bar order: Home · Rates · Convert ·
     * Account. History is a pushed route. Kept identical to
     * `PrimaryDestination.entries` (guarded by `RoutesCompatibilityTest`).
     */
    val topLevel = setOf(HOME, RATES, CONVERTER, ACCOUNT)
}
