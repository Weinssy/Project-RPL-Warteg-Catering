package com.wartegpaksanam.app.data.repository

import com.wartegpaksanam.app.core.datastore.UserPreferencesDataStore
import com.wartegpaksanam.app.core.network.ApiResult
import com.wartegpaksanam.app.core.network.WartegApiService
import com.wartegpaksanam.app.core.network.safeApiCall
import com.wartegpaksanam.app.data.model.CreatePosTransactionRequestDto
import com.wartegpaksanam.app.data.model.PosCatalogResponseDto
import com.wartegpaksanam.app.data.model.PosTransactionDto
import com.wartegpaksanam.app.data.model.PosTransactionsListResponseDto
import com.wartegpaksanam.app.data.model.resolveMedia
import kotlinx.serialization.json.Json

class PosRepository(
    private val api: WartegApiService,
    private val preferences: UserPreferencesDataStore,
    private val json: Json
) {

    fun currentBaseUrl(): String = preferences.currentBaseUrl()

    suspend fun getPosCatalog(): ApiResult<PosCatalogResponseDto> {
        val baseUrl = currentBaseUrl()
        return safeApiCall(
            json = json,
            call = { api.getPosCatalog() },
            isOk = { it.ok },
            errorMessage = { it.pesan },
            transform = { dto ->
                dto.copy(
                    menus = dto.menus.map { it.resolveMedia(baseUrl) },
                    config = dto.config?.resolveMedia(baseUrl)
                )
            }
        )
    }

    suspend fun getPosTransactions(tanggal: String? = null): ApiResult<PosTransactionsListResponseDto> {
        return safeApiCall(
            json = json,
            call = { api.getPosTransactions(tanggal?.takeIf { it.isNotBlank() }) },
            isOk = { it.ok },
            errorMessage = { it.pesan },
            transform = { it }
        )
    }

    suspend fun createPosTransaction(
        request: CreatePosTransactionRequestDto
    ): ApiResult<PosTransactionDto> {
        return safeApiCall(
            json = json,
            call = { api.createPosTransaction(request) },
            isOk = { it.ok && it.transaction != null },
            errorMessage = { it.pesan },
            transform = { dto -> dto.transaction!! }
        )
    }
}
