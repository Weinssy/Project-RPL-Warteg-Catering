package com.wartegpaksanam.app.data.repository

import com.wartegpaksanam.app.core.datastore.CartDraftState
import com.wartegpaksanam.app.core.datastore.SavedCustomerHistory
import com.wartegpaksanam.app.core.datastore.UserPreferencesDataStore
import com.wartegpaksanam.app.core.network.ApiResult
import com.wartegpaksanam.app.core.network.WartegApiService
import com.wartegpaksanam.app.core.network.safeApiCall
import com.wartegpaksanam.app.core.network.toImageMultipartPart
import com.wartegpaksanam.app.core.util.MediaHelper
import com.wartegpaksanam.app.data.model.CatalogResponseDto
import com.wartegpaksanam.app.data.model.CreateOrderRequestDto
import com.wartegpaksanam.app.data.model.CreateOrderResponseDto
import com.wartegpaksanam.app.data.model.LookupOrdersRequestDto
import com.wartegpaksanam.app.data.model.OrderDetailResponseDto
import com.wartegpaksanam.app.data.model.OrderWithDetailsDto
import com.wartegpaksanam.app.data.model.StoreConfigDto
import com.wartegpaksanam.app.data.model.UploadProofResponseDto
import com.wartegpaksanam.app.data.model.resolveMedia
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

class CustomerRepository(
    private val api: WartegApiService,
    private val preferences: UserPreferencesDataStore,
    private val json: Json
) {

    val baseUrlFlow: Flow<String> get() = preferences.baseUrlFlow
    val cartDraftFlow: Flow<CartDraftState> get() = preferences.cartDraftFlow
    val savedOrdersFlow: Flow<SavedCustomerHistory> get() = preferences.savedOrdersFlow

    fun currentBaseUrl(): String = preferences.currentBaseUrl()

    suspend fun setBaseUrl(url: String) = preferences.setBaseUrl(url)

    suspend fun saveCartDraft(draft: CartDraftState) = preferences.saveCartDraft(draft)

    suspend fun clearCart() = preferences.clearCart()

    suspend fun recordCustomerOrder(noWa: String, kode: String, tokenNota: String) =
        preferences.recordCustomerOrder(noWa = noWa, kode = kode, tokenNota = tokenNota)

    suspend fun getCatalog(tanggal: String? = null): ApiResult<CatalogResponseDto> {
        val baseUrl = currentBaseUrl()
        return safeApiCall(
            json = json,
            call = { api.getCatalog(tanggal?.takeIf { it.isNotBlank() }) },
            isOk = { it.ok },
            errorMessage = { it.pesan },
            transform = { dto ->
                dto.copy(menus = dto.menus.map { it.resolveMedia(baseUrl) })
            }
        )
    }

    suspend fun getStoreConfig(): ApiResult<StoreConfigDto> {
        val baseUrl = currentBaseUrl()
        return safeApiCall(
            json = json,
            call = { api.getStoreConfig() },
            isOk = { it.ok && it.config != null },
            errorMessage = { it.pesan ?: "Konfigurasi toko tidak tersedia." },
            transform = { dto ->
                dto.config!!.resolveMedia(baseUrl)
            }
        )
    }

    suspend fun createOrder(request: CreateOrderRequestDto): ApiResult<CreateOrderResponseDto> {
        val result = safeApiCall(
            json = json,
            call = { api.createOrder(request) },
            isOk = { it.ok && !it.kode.isNullOrBlank() && !it.tokenNota.isNullOrBlank() },
            errorMessage = { it.pesan },
            transform = { it }
        )
        if (result is ApiResult.Success) {
            val data = result.data
            val kode = data.kode
            val token = data.tokenNota
            if (!kode.isNullOrBlank() && !token.isNullOrBlank()) {
                preferences.recordCustomerOrder(
                    noWa = request.noWa,
                    kode = kode,
                    tokenNota = token
                )
                preferences.clearCart()
            }
        }
        return result
    }

    suspend fun lookupOrders(noWa: String, kode: String = ""): ApiResult<List<OrderWithDetailsDto>> {
        val baseUrl = currentBaseUrl()
        return safeApiCall(
            json = json,
            call = { api.lookupOrders(LookupOrdersRequestDto(noWa = noWa.trim(), kode = kode.trim())) },
            isOk = { it.ok },
            errorMessage = { it.pesan },
            transform = { dto ->
                dto.orders.map { it.resolveMedia(baseUrl) }
            }
        )
    }

    suspend fun getOrderDetail(kode: String, token: String): ApiResult<OrderDetailResponseDto> {
        val baseUrl = currentBaseUrl()
        return safeApiCall(
            json = json,
            call = { api.getOrderDetail(kode = kode.trim(), token = token.trim()) },
            isOk = { it.ok && it.order != null },
            errorMessage = { it.pesan },
            transform = { dto ->
                dto.copy(
                    order = dto.order?.resolveMedia(baseUrl),
                    config = dto.config?.resolveMedia(baseUrl)
                )
            }
        )
    }

    suspend fun uploadPaymentProof(
        kode: String,
        token: String,
        file: File
    ): ApiResult<UploadProofResponseDto> {
        val baseUrl = currentBaseUrl()
        val tokenBody = token.trim().toRequestBody("text/plain".toMediaType())
        val filePart = file.toImageMultipartPart("file")
        return safeApiCall(
            json = json,
            call = { api.uploadPaymentProof(kode = kode.trim(), token = tokenBody, file = filePart) },
            isOk = { it.ok },
            errorMessage = { it.pesan },
            transform = { dto ->
                dto.copy(
                    buktiBayarUrl = MediaHelper.resolveMediaUrl(dto.buktiBayarUrl, "bukti", baseUrl)
                )
            }
        )
    }
}
