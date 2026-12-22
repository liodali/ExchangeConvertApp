package dali.hamza.shared.data.storage

import dali.hamza.shared.domain.models.DataTier
import platform.Foundation.NSUserDefaults

/**
 * iOS implementation backed by NSUserDefaults.
 */
class IosSessionStorage : ISessionStorage {

    private val defaults = NSUserDefaults.standardUserDefaults

    override fun getCurrency(): String =
        defaults.stringForKey(KEY_CURRENCY) ?: DEFAULT_CURRENCY

    override fun setCurrency(value: String) {
        defaults.setObject(value, forKey = KEY_CURRENCY)
    }

    override fun getLastUpdate(): Long =
        defaults.doubleForKey(KEY_LAST_UPDATE).toLong()

    override fun getUsername(): String {
        // rebrand migration: "SOVEREIGN" was only ever the default — map
        // persisted old-default installs onto the new one (real names pass through)
        val stored = defaults.stringForKey(KEY_USERNAME) ?: return DEFAULT_USERNAME
        return if (stored == LEGACY_DEFAULT_USERNAME) DEFAULT_USERNAME else stored
    }

    override fun setUsername(value: String) {
        defaults.setObject(value, forKey = KEY_USERNAME)
    }

    override fun getLanguageOverride(): String? =
        defaults.stringForKey(KEY_LANGUAGE_OVERRIDE)

    override fun setLanguageOverride(tag: String?) {
        if (tag != null) {
            defaults.setObject(tag, forKey = KEY_LANGUAGE_OVERRIDE)
        } else {
            defaults.removeObjectForKey(KEY_LANGUAGE_OVERRIDE)
        }
    }

    override fun setLastUpdate(timestamp: Long) {
        defaults.setObject(timestamp.toDouble(), forKey = KEY_LAST_UPDATE)
    }

    override fun getNotificationsEnabled(): Boolean =
        // boolForKey returns NO for absent keys — check presence so the
        // default stays `true` until the user opts out.
        if (defaults.objectForKey(KEY_NOTIFICATIONS) == null) {
            true
        } else {
            defaults.boolForKey(KEY_NOTIFICATIONS)
        }

    override fun setNotificationsEnabled(enabled: Boolean) {
        defaults.setBool(enabled, forKey = KEY_NOTIFICATIONS)
    }

    override fun getDefaultPair(): String =
        defaults.stringForKey(KEY_DEFAULT_PAIR) ?: DEFAULT_PAIR

    override fun setDefaultPair(pair: String) {
        defaults.setObject(pair, forKey = KEY_DEFAULT_PAIR)
    }

    override fun getDataTier(): DataTier =
        when (defaults.stringForKey(KEY_DATA_TIER)) {
            DataTier.SOVEREIGN.name -> DataTier.SOVEREIGN
            else -> DataTier.GUEST
        }

    override fun setDataTier(tier: DataTier) {
        defaults.setObject(tier.name, forKey = KEY_DATA_TIER)
    }

    override fun getBiometricUnlock(): Boolean =
        if (defaults.objectForKey(KEY_BIOMETRIC_UNLOCK) == null) {
            false
        } else {
            defaults.boolForKey(KEY_BIOMETRIC_UNLOCK)
        }

    override fun setBiometricUnlock(enabled: Boolean) {
        defaults.setBool(enabled, forKey = KEY_BIOMETRIC_UNLOCK)
    }

    override fun getMarketPreferences(): List<String> =
        defaults.stringForKey(KEY_MARKET_PREFERENCES)
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

    override fun setMarketPreferences(codes: List<String>) {
        defaults.setObject(codes.joinToString(","), forKey = KEY_MARKET_PREFERENCES)
    }

    override fun getFavouriteMarkets(): String? =
        defaults.stringForKey(KEY_FAVOURITE_MARKETS)

    override fun setFavouriteMarkets(json: String) {
        defaults.setObject(json, forKey = KEY_FAVOURITE_MARKETS)
    }

    // boolForKey answers NO for absent keys, which IS the default here
    override fun getOnboardingComplete(): Boolean =
        defaults.boolForKey(KEY_ONBOARDING_COMPLETE)

    override fun setOnboardingComplete(value: Boolean) {
        defaults.setBool(value, forKey = KEY_ONBOARDING_COMPLETE)
    }

    override fun getThemeMode(): String =
        defaults.stringForKey(KEY_THEME_MODE) ?: "dark"

    override fun setThemeMode(mode: String) {
        defaults.setObject(mode, forKey = KEY_THEME_MODE)
    }

    override fun getColorPalette(): String =
        defaults.stringForKey(KEY_COLOR_PALETTE) ?: "sovereign"

    override fun setColorPalette(palette: String) {
        defaults.setObject(palette, forKey = KEY_COLOR_PALETTE)
    }

    override fun getChartStyle(): String =
        defaults.stringForKey(KEY_CHART_STYLE) ?: "line"

    override fun setChartStyle(style: String) {
        defaults.setObject(style, forKey = KEY_CHART_STYLE)
    }

    override fun getWidgetRealtime(): Boolean = defaults.boolForKey(KEY_WIDGET_REALTIME)

    override fun setWidgetRealtime(enabled: Boolean) {
        defaults.setBool(enabled, forKey = KEY_WIDGET_REALTIME)
    }

    // ---- server-push alert session (Phase 2) ----

    override fun getInstallId(): String? =
        defaults.stringForKey(KEY_INSTALL_ID)

    override fun setInstallId(value: String) {
        defaults.setObject(value, forKey = KEY_INSTALL_ID)
    }

    override fun getSessionToken(): String? =
        defaults.stringForKey(KEY_SESSION_TOKEN)

    override fun setSessionToken(token: String?) {
        if (token == null) {
            defaults.removeObjectForKey(KEY_SESSION_TOKEN)
        } else {
            defaults.setObject(token, forKey = KEY_SESSION_TOKEN)
        }
    }

    override fun getSessionExpiresAt(): Long =
        defaults.doubleForKey(KEY_SESSION_EXPIRES_AT).toLong()

    override fun setSessionExpiresAt(timestamp: Long) {
        defaults.setObject(timestamp.toDouble(), forKey = KEY_SESSION_EXPIRES_AT)
    }

    override fun getLastPushToken(): String? =
        defaults.stringForKey(KEY_LAST_PUSH_TOKEN)

    override fun setLastPushToken(token: String?) {
        if (token == null) {
            defaults.removeObjectForKey(KEY_LAST_PUSH_TOKEN)
        } else {
            defaults.setObject(token, forKey = KEY_LAST_PUSH_TOKEN)
        }
    }

    // ---- converter restore (last pair + typed amount) ----

    override fun getConverterPair(): String? =
        defaults.stringForKey(KEY_CONVERTER_PAIR)

    override fun setConverterPair(pair: String) {
        defaults.setObject(pair, forKey = KEY_CONVERTER_PAIR)
    }

    override fun getConverterAmount(): String? =
        defaults.stringForKey(KEY_CONVERTER_AMOUNT)

    override fun setConverterAmount(text: String?) {
        if (text.isNullOrEmpty()) {
            defaults.removeObjectForKey(KEY_CONVERTER_AMOUNT)
        } else {
            defaults.setObject(text, forKey = KEY_CONVERTER_AMOUNT)
        }
    }

    override fun getConverterFromUnit(): String? =
        defaults.stringForKey(KEY_CONVERTER_UNIT)

    override fun setConverterFromUnit(unit: String?) {
        if (unit == null) {
            defaults.removeObjectForKey(KEY_CONVERTER_UNIT)
        } else {
            defaults.setObject(unit, forKey = KEY_CONVERTER_UNIT)
        }
    }

    private companion object {
        const val KEY_DATA_TIER = "data_tier"
        const val KEY_BIOMETRIC_UNLOCK = "biometric_unlock"
        const val KEY_CURRENCY = "currency"
        const val KEY_USERNAME = "username"
        const val KEY_LAST_UPDATE = "last_time_update_rates"
        const val KEY_LAST_PUSH_TOKEN = "last_push_token"
        const val KEY_NOTIFICATIONS = "notifications_enabled"
        const val KEY_DEFAULT_PAIR = "default_pair"
        const val KEY_MARKET_PREFERENCES = "market_preferences"
        const val KEY_FAVOURITE_MARKETS = "favourite_markets"
        const val KEY_ONBOARDING_COMPLETE = "onboarding_complete"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_COLOR_PALETTE = "color_palette"
        const val KEY_CHART_STYLE = "chart_style"
        const val KEY_WIDGET_REALTIME = "widget_realtime"
        const val KEY_INSTALL_ID = "push_install_id"
        const val KEY_SESSION_TOKEN = "push_session_token"
        const val KEY_SESSION_EXPIRES_AT = "push_session_expires_at"
        const val KEY_LANGUAGE_OVERRIDE = "language_override"
        const val KEY_CONVERTER_PAIR = "converter_pair"
        const val KEY_CONVERTER_AMOUNT = "converter_amount"
        const val KEY_CONVERTER_UNIT = "converter_unit"
    }
}

actual fun createSessionStorage(): ISessionStorage = IosSessionStorage()
