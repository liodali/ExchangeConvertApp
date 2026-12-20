package dali.hamza.shared.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dali.hamza.shared.domain.models.Currency
import dali.hamza.shared.platform.isIos
import dali.hamza.shared.ui.icons.Icons
import dali.hamza.shared.ui.icons.outlined.Search
import echangecurrencyapp.shared.generated.resources.Res
import echangecurrencyapp.shared.generated.resources.common_clear
import echangecurrencyapp.shared.generated.resources.common_search
import echangecurrencyapp.shared.generated.resources.rates_no_match_body
import echangecurrencyapp.shared.generated.resources.rates_no_match_title
import org.jetbrains.compose.resources.stringResource

/**
 * Searchable currency picker, hosted in a modal bottom sheet
 * (shared replacement of the Android [CurrenciesPicker] dialog and the inline
 * SwiftUI picker inside RatesView).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencyPickerSheet(
    visible: Boolean,
    currencies: List<Currency>,
    title: String,
    onDismiss: () -> Unit,
    onCurrencySelected: (Currency) -> Unit,
    /**
     * Hide metals/crypto (asset codes): the To side of a conversion is
     * always fiat — metals convert one way only (metal → currency).
     */
    fiatOnly: Boolean = false,
    /**
     * Metals only: the From slot currently holds a metal, so the sheet
     * lists metals exclusively (metal ↔ metal never converts — the sheet
     * still shows them; the ViewModel rejects same-code pairs).
     */
    metalOnly: Boolean = false,
    /**
     * Hide metals only (fiats + cryptos stay): the From slot currently
     * holds a currency, so the metals group is irrelevant noise.
     */
    hideMetals: Boolean = false,
) {
    if (!visible) return

    var query by remember { mutableStateOf("") }

    // one pure rule for selection + alphabetical order + search (testable)
    val filtered = remember(query, currencies, fiatOnly, metalOnly, hideMetals) {
        CurrencyPickerFilter.filter(currencies, query, fiatOnly, metalOnly, hideMetals)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = if (isIos()) Modifier else Modifier.windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
            ),
        ) {
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.padding(vertical = 4.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(Res.string.common_search)) },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        Text(
                            text = stringResource(Res.string.common_clear),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable { query = "" }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.padding(vertical = 4.dp))
            if (filtered.isEmpty()) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp)) {
                    Text(
                        text = stringResource(Res.string.rates_no_match_title, query),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(Res.string.rates_no_match_body),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
            ) {
                items(filtered, key = { it.name }) { currency ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onCurrencySelected(currency)
                                onDismiss()
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = currency.name,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.padding(horizontal = 8.dp))
                        Text(
                            text = currency.fullCountryName,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}
