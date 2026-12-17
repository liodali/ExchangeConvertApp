package dali.hamza.shared.data.rates

import dali.hamza.shared.database.AppDatabase

/**
 * [RatesSnapshotStorage] over the SQLDelight `CurrencyRate` table: one
 * snapshot per base, every row carrying the same fetch time and expiry.
 */
class SqlDelightRatesSnapshotStorage(private val database: AppDatabase) : RatesSnapshotStorage {

    override suspend fun read(base: String): RatesSnapshot? {
        val rows = database.currenciesQueries.selectRatesByBaseCurrency(base).executeAsList()
        if (rows.isEmpty()) return null
        return RatesSnapshot(
            rates = rows.associate { it.name to it.rate },
            fetchedAt = rows.first().time,
            // one expiry per snapshot; the minimum only guards against a
            // half-written table, and the conservative reading is "expired"
            expiresAt = rows.minOf { it.expiresAt },
        )
    }

    override suspend fun replace(base: String, snapshot: RatesSnapshot) {
        database.currenciesQueries.transaction {
            // the table has no unique key on (name, base), so inserting alone
            // would append a second copy — drop this base's rows first
            database.currenciesQueries.deleteRatesByBaseCurrency(base)
            snapshot.rates.forEach { (target, rate) ->
                database.currenciesQueries.insertRate(
                    name = target,
                    rate = rate,
                    time = snapshot.fetchedAt,
                    baseCurrency = base,
                    expiresAt = snapshot.expiresAt,
                )
            }
        }
    }
}
