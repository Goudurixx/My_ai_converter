package com.goudurixx.myaiconverter.domain.usecase

import com.goudurixx.myaiconverter.domain.repository.CurrencyRepository
import javax.inject.Inject

class FilterOnQueryUseCase @Inject constructor(
    private val repository: CurrencyRepository,
) {

    suspend operator fun invoke(query: String?) {
        repository.filterCurrencies(query)
    }
}