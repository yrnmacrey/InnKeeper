package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppearanceMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.innkeeperDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "innkeeper_preferences"
)

data class PrinterRoutingSettings(
    val cashierPrinterAddress: String = "",
    val cashierPrinterName: String = "",
    val kitchenPrinterAddress: String = "",
    val kitchenPrinterName: String = "",
    val barPrinterAddress: String = "",
    val barPrinterName: String = "",
    val paperWidthMm: Int = 58
)

class AppearancePreferences(context: Context) {
    private val dataStore = context.applicationContext.innkeeperDataStore

    private object Keys {
        val APPEARANCE_MODE = stringPreferencesKey("appearance_mode")
        val OFFLINE_MODE = booleanPreferencesKey("offline_resilience_mode")
        val CASHIER_ADDR = stringPreferencesKey("printer_cashier_addr")
        val CASHIER_NAME = stringPreferencesKey("printer_cashier_name")
        val KITCHEN_ADDR = stringPreferencesKey("printer_kitchen_addr")
        val KITCHEN_NAME = stringPreferencesKey("printer_kitchen_name")
        val BAR_ADDR = stringPreferencesKey("printer_bar_addr")
        val BAR_NAME = stringPreferencesKey("printer_bar_name")
        val PAPER_WIDTH = intPreferencesKey("printer_paper_width_mm")
    }

    val appearanceMode: Flow<AppearanceMode> = dataStore.data.map { prefs ->
        AppearanceMode.fromRaw(prefs[Keys.APPEARANCE_MODE])
    }

    val offlineMode: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.OFFLINE_MODE] ?: false
    }

    val printerRouting: Flow<PrinterRoutingSettings> = dataStore.data.map { prefs ->
        PrinterRoutingSettings(
            cashierPrinterAddress = prefs[Keys.CASHIER_ADDR] ?: "",
            cashierPrinterName = prefs[Keys.CASHIER_NAME] ?: "",
            kitchenPrinterAddress = prefs[Keys.KITCHEN_ADDR] ?: "",
            kitchenPrinterName = prefs[Keys.KITCHEN_NAME] ?: "",
            barPrinterAddress = prefs[Keys.BAR_ADDR] ?: "",
            barPrinterName = prefs[Keys.BAR_NAME] ?: "",
            paperWidthMm = prefs[Keys.PAPER_WIDTH] ?: 58
        )
    }

    suspend fun setAppearanceMode(mode: AppearanceMode) {
        dataStore.edit { prefs -> prefs[Keys.APPEARANCE_MODE] = mode.name }
    }

    suspend fun setOfflineMode(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.OFFLINE_MODE] = enabled }
    }

    suspend fun assignPrinter(station: String, address: String, name: String) {
        dataStore.edit { prefs ->
            when (station) {
                "CASHIER" -> {
                    prefs[Keys.CASHIER_ADDR] = address
                    prefs[Keys.CASHIER_NAME] = name
                }
                "KITCHEN" -> {
                    prefs[Keys.KITCHEN_ADDR] = address
                    prefs[Keys.KITCHEN_NAME] = name
                }
                "BAR" -> {
                    prefs[Keys.BAR_ADDR] = address
                    prefs[Keys.BAR_NAME] = name
                }
            }
        }
    }

    suspend fun setPaperWidth(mm: Int) {
        dataStore.edit { prefs -> prefs[Keys.PAPER_WIDTH] = mm }
    }
}
