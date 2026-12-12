package dali.hamza.shared.ui.navigation

import androidx.compose.runtime.Composable
import echangecurrencyapp.shared.generated.resources.Res
import echangecurrencyapp.shared.generated.resources.nav_account
import echangecurrencyapp.shared.generated.resources.nav_convert
import echangecurrencyapp.shared.generated.resources.nav_home
import echangecurrencyapp.shared.generated.resources.nav_rates
import org.jetbrains.compose.resources.stringResource

/**
 * Localised compact-bar label, resolved once in shared Compose resources so
 * platform chrome (Android bar, native iOS glass) never keeps its own copy.
 * Native hosts receive the resolved strings through [NativeBarSnapshot].
 */
@Composable
fun PrimaryDestination.label(): String = when (this) {
    PrimaryDestination.HOME -> stringResource(Res.string.nav_home)
    PrimaryDestination.RATES -> stringResource(Res.string.nav_rates)
    PrimaryDestination.CONVERT -> stringResource(Res.string.nav_convert)
    PrimaryDestination.ACCOUNT -> stringResource(Res.string.nav_account)
}

/** Labels in compact navigation order (parallel to [PrimaryDestination] entries). */
@Composable
fun primaryDestinationLabels(): List<String> = PrimaryDestination.entries.map { it.label() }
