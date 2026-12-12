package dali.hamza.shared.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dali.hamza.shared.data.favourites.FavouritePair
import dali.hamza.shared.data.favourites.FavouritesRepository
import dali.hamza.shared.data.session.PushSessionManager
import dali.hamza.shared.data.storage.ISessionStorage
import dali.hamza.shared.domain.models.DataTier
import dali.hamza.shared.domain.repository.IRepository
import dali.hamza.shared.platform.currentEpochMillis
import dali.hamza.shared.ui.components.LedgerChartStyle
import dali.hamza.shared.ui.theme.LedgerColorPalette
import dali.hamza.shared.ui.theme.LedgerThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Account cluster state (design frame `qDCZE`) — KMP-safe, no platform
 * ViewModel base. Backed by [ISessionStorage] preference keys; the
 * repository is optional (guest-mode ledger clearing) and the favourites
 * repository is optional (Phase 4 watchlist; absent in bare previews).
 */
class AccountViewModel(
    private val storage: ISessionStorage,
    private val repository: IRepository? = null,
    private val pushSessionManager: PushSessionManager? = null,
    private val favouritesRepository: FavouritesRepository? = null,
) {

    private val viewModelScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** Profile display name — shared with the dashboard top bar. */
    var username by mutableStateOf(storage.getUsername())
        private set

    /** Push notifications preference (persisted). */
    var notificationsEnabled by mutableStateOf(storage.getNotificationsEnabled())
        private set

    /** Account data tier — guests get hourly rates, Sovereign realtime. */
    val dataTier: DataTier get() = storage.getDataTier()

    /** Biometric app lock (persisted, disabled by default). */
    var biometricUnlock by mutableStateOf(storage.getBiometricUnlock())
        private set

    /** Fallback flow when no repository is wired (bare previews/tests). */
    private val noFavourites = MutableStateFlow<List<FavouritePair>>(emptyList())

    /**
     * The ordered favourite pairs (Phase 4, Option C) — the single reactive
     * source. Account observes this flow; the old three-slot snapshot state
     * is gone.
     */
    val favourites: StateFlow<List<FavouritePair>>
        get() = favouritesRepository?.favourites ?: noFavourites

    /** Appearance mode (persisted; Account → Appearance). */
    var themeMode by mutableStateOf(LedgerThemeMode.fromStored(storage.getThemeMode()))
        private set

    /** Dark color palette (persisted; Account → Appearance). */
    var colorPalette by mutableStateOf(LedgerColorPalette.fromStored(storage.getColorPalette()))
        private set

    /** Historical-chart rendering style (persisted; Account → Appearance). */
    var chartStyle by mutableStateOf(LedgerChartStyle.fromStored(storage.getChartStyle()))
        private set

    fun updateBiometricUnlock(enabled: Boolean) {
        biometricUnlock = enabled
        storage.setBiometricUnlock(enabled)
    }

    /** Append a favourite pair (repo dedupes; the list is unbounded). */
    fun addFavourite(pair: FavouritePair) = favouritesRepository?.add(pair)

    /** Remove a favourite — never touches its rate alerts. */
    fun removeFavourite(pair: FavouritePair) = favouritesRepository?.remove(pair)

    /** Reorder favourites (long-press drag; the repo bounds-checks). */
    fun moveFavourite(from: Int, to: Int) = favouritesRepository?.move(from, to)

    /** Bulk replace (onboarding handoff) — dedupes, preserves order. */
    fun replaceAllFavourites(pairs: List<FavouritePair>) = favouritesRepository?.replaceAll(pairs)

    /**
     * Legacy three-slot market preferences — written only for rollback:
     * widgets and pre-Phase-4 builds read the "market_preferences" key.
     * The live watchlist is the favourites list above.
     */
    fun replaceMarketPreferences(codes: List<String>) {
        storage.setMarketPreferences(codes.take(3))
    }

    fun updateThemeMode(mode: LedgerThemeMode) {
        themeMode = mode
        storage.setThemeMode(mode.stored)
    }

    fun updateColorPalette(palette: LedgerColorPalette) {
        colorPalette = palette
        storage.setColorPalette(palette.stored)
    }

    fun updateChartStyle(style: LedgerChartStyle) {
        chartStyle = style
        storage.setChartStyle(style.stored)
    }

    /** Design persona email, derived from the username. */
    val email: String
        get() = "${username.lowercase().filter { it.isLetterOrDigit() }}@dinarly.app"

    fun toggleNotifications() {
        notificationsEnabled = !notificationsEnabled
        storage.setNotificationsEnabled(notificationsEnabled)
        // mirror the preference server-side: pause/resume this device's push
        // (best-effort — the local engine gate above stays authoritative)
        viewModelScope.launch {
            runCatching { pushSessionManager?.setDevicePaused(!notificationsEnabled) }
        }
    }

    /** "Edit Profile" — persists the new display name. */
    fun rename(value: String) {
        val name = value.trim()
        if (name.isEmpty()) return
        storage.setUsername(name)
        username = storage.getUsername()
    }

    /** In-app language override (null = follow the phone language). */
    val languageOverride: String?
        get() = storage.getLanguageOverride()

    fun setLanguageOverride(tag: String?) = storage.setLanguageOverride(tag)

    /**
     * Guest-mode "Clear Local Ledger" — wipes every recorded exchange
     * from this device. No-op when the repository isn't wired.
     */
    fun clearLedger(onCleared: () -> Unit = {}) {
        val repo = repository ?: return
        viewModelScope.launch {
            repo.clearTransactions()
            onCleared()
        }
    }

    /**
     * Relative age of the last sync in whole minutes (null = never
     * synced). The screen formats it into localized copy ("JUST NOW" /
     * "4M AGO" …) — VMs cannot call stringResource.
     */
    fun lastSyncMinutes(): Int? {
        val last = storage.getLastUpdate()
        if (last <= 0L) return null
        return ((currentEpochMillis() - last) / 60_000L).toInt()
    }
}
