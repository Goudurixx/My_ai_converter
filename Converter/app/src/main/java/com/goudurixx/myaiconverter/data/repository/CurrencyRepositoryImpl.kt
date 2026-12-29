package com.goudurixx.myaiconverter.data.repository

import android.util.Log
import com.chaquo.python.PyObject
import com.chaquo.python.Python
import com.goudurixx.myaiconverter.core.DEFAULT_CURRENCY
import com.goudurixx.myaiconverter.domain.model.CurrencyInfo
import com.goudurixx.myaiconverter.domain.repository.CurrencyRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CurrencyRepositoryImpl @Inject constructor() : CurrencyRepository {
    val py = Python.getInstance()
    val module = py.getModule("currency_service").apply {
        callAttr("initialize", DEFAULT_CURRENCY)
    }
    val emojiModule = py.getModule("code_emoji_service")
    val symbolsModule = py.getModule("code_symbols_service")
    private val _isSyncing = MutableStateFlow(false)
    override val isSyncing = _isSyncing.asStateFlow()

    private val _currenciesFlow = MutableStateFlow<List<CurrencyInfo>>(emptyList())
    override val currenciesFlow = _currenciesFlow.asStateFlow()

    private val _selectedCurrenciesFlow = MutableStateFlow<List<CurrencyInfo>>(emptyList())
    override val selectedCurrenciesFlow = _selectedCurrenciesFlow.asStateFlow()


    private val syncMutex = Mutex()
    private var currentQuery: String? = null

    override suspend fun syncIfNeeded() {
        withContext(Dispatchers.IO) {
            // Both screens ask for a sync on startup: only one should download the rates
            syncMutex.withLock {
                try {
                    if (module.callAttr("needs_sync").toBoolean()) {
                        // Show the loader only when there are no cached rates to display
                        _isSyncing.value = module.callAttr("get_db_count").toInt() == 0
                        module.callAttr("populate_database")
                        getSelectedCurrencies()
                    }
                } catch (e: Exception) {
                    Log.e("CurrencyRepImpl", "Sync failed", e)
                } finally {
                    _isSyncing.value = false
                }
            }
            filterCurrencies(currentQuery)
        }
    }

    override suspend fun filterCurrencies(query: String?) {
        currentQuery = query
        withContext(Dispatchers.IO) {
            try {
                val pyList = module.callAttr("get_filtered_currencies", query).asList()
                val currencies = pyList.map { item ->
                    val map = item.asMap()
                    CurrencyInfo(
                        code = map[PyObject.fromJava("code")].toString(),
                        name = map[PyObject.fromJava("name")].toString(),
                        rate = map[PyObject.fromJava("rate")]?.toDouble(),
                        selected = map[PyObject.fromJava("selected")]?.toInt() == 1,
                    )
                }
                _currenciesFlow.update {
                    currencies
                }
            } catch (e: Exception) {
                Log.e("CurrencyRepImpl", "${e.message}")
            }
        }
    }

    override suspend fun getSelectedCurrencies(): Result<Int> {
        try {
            val pyList = module.callAttr("get_selected_currencies").asList()
            val currencies = pyList.map { item ->
                val map = item.asMap()
                CurrencyInfo(
                    code = map[PyObject.fromJava("code")].toString(),
                    name = map[PyObject.fromJava("name")].toString(),
                    rate = map[PyObject.fromJava("rate")]?.toDouble(),
                    selected = map[PyObject.fromJava("selected")]?.toInt() == 1,
                )
            }
            _selectedCurrenciesFlow.update {
                currencies
            }
            return Result.success(currencies.size)
        } catch (e: Exception) {
            Log.e("CurrRepImpl", "Error : $e")
            return Result.failure(e)
        }
    }

    override suspend fun selectCurrency(code: String, isSelected: Boolean): Result<Boolean> =
        withContext(Dispatchers.IO) {
            try {
                // SET Selected attribute to code
                module.callAttr("toggle_currency_selection", code, isSelected)
                filterCurrencies(currentQuery)
                Result.success(isSelected)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override fun getCurrencyEmoji(code: String): Result<String> {
        try {
            return Result.success(emojiModule.callAttr("get_flag_dynamic", code).toString())
        } catch (e: Exception) {
            Log.e("Impl", "${e.message}")
            return Result.failure(e)
        }
    }

    override fun getCurrencySymbol(code: String): Result<String> {
        try {
            return Result.success(symbolsModule.callAttr("get_symbols_from_code", code.uppercase()).toString())
        } catch (e: Exception) {
            Log.e("Impl", "${e.message}")
            return Result.failure(e)
        }
    }
}
