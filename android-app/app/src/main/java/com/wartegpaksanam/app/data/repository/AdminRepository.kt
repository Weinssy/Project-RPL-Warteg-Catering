package com.wartegpaksanam.app.data.repository

import com.wartegpaksanam.app.core.datastore.StoredAdminSession
import com.wartegpaksanam.app.core.datastore.UserPreferencesDataStore
import com.wartegpaksanam.app.core.network.ApiResult
import com.wartegpaksanam.app.core.network.WartegApiService
import com.wartegpaksanam.app.core.network.safeApiCall
import com.wartegpaksanam.app.core.network.toImageMultipartPart
import com.wartegpaksanam.app.core.util.MediaHelper
import com.wartegpaksanam.app.data.model.AdminUserDto
import com.wartegpaksanam.app.data.model.AdminUploadResponseDto
import com.wartegpaksanam.app.data.model.CatalogResponseDto
import com.wartegpaksanam.app.data.model.ChangePasswordRequestDto
import com.wartegpaksanam.app.data.model.CreateAccountRequestDto
import com.wartegpaksanam.app.data.model.DashboardResponseDto
import com.wartegpaksanam.app.data.model.LoginRequestDto
import com.wartegpaksanam.app.data.model.OrderWithDetailsDto
import com.wartegpaksanam.app.data.model.RecapResponseDto
import com.wartegpaksanam.app.data.model.SaveMenuRequestDto
import com.wartegpaksanam.app.data.model.SaveMenuResponseDto
import com.wartegpaksanam.app.data.model.SaveQrisRequestDto
import com.wartegpaksanam.app.data.model.StoreConfigDto
import com.wartegpaksanam.app.data.model.ToggleMenuRequestDto
import com.wartegpaksanam.app.data.model.ToggleMenuResponseDto
import com.wartegpaksanam.app.data.model.UpdateOrderStatusRequestDto
import com.wartegpaksanam.app.data.model.UpdateOrderStatusResponseDto
import com.wartegpaksanam.app.data.model.UpdateProfileRequestDto
import com.wartegpaksanam.app.data.model.VerifyPaymentRequestDto
import com.wartegpaksanam.app.data.model.VerifyPaymentResponseDto
import com.wartegpaksanam.app.data.model.resolveMedia
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

class AdminRepository(
    private val api: WartegApiService,
    private val preferences: UserPreferencesDataStore,
    private val json: Json
) {

    val adminSessionFlow: Flow<StoredAdminSession?> get() = preferences.adminSessionFlow

    fun currentBaseUrl(): String = preferences.currentBaseUrl()

    fun currentAdminToken(): String? = preferences.currentAdminToken()

    suspend fun login(username: String, password: String): ApiResult<StoredAdminSession> {
        val baseUrl = currentBaseUrl()
        val result = safeApiCall(
            json = json,
            call = {
                api.login(
                    LoginRequestDto(
                        username = username.trim(),
                        password = password
                    )
                )
            },
            isOk = { it.ok && !it.token.isNullOrBlank() && it.admin != null },
            errorMessage = { it.pesan },
            transform = { dto ->
                val resolvedAdmin = dto.admin!!.resolveMedia(baseUrl)
                StoredAdminSession(token = dto.token!!.trim(), admin = resolvedAdmin)
            }
        )
        if (result is ApiResult.Success) {
            preferences.saveAdminSession(result.data.token, result.data.admin)
        }
        return result
    }

    suspend fun logout(): ApiResult<Unit> {
        try {
            safeApiCall(
                json = json,
                call = { api.logout() },
                isOk = { it.ok },
                errorMessage = { it.pesan },
                transform = { Unit }
            )
        } finally {
            withContext(NonCancellable) {
                preferences.clearAdminSession()
            }
        }
        return ApiResult.Success(Unit)
    }

    suspend fun refreshCurrentAdmin(): ApiResult<AdminUserDto> {
        val baseUrl = currentBaseUrl()
        val result = safeApiCall(
            json = json,
            call = { api.getAdminMe() },
            isOk = { it.ok && it.admin != null },
            errorMessage = { it.pesan },
            transform = { dto -> dto.admin!!.resolveMedia(baseUrl) }
        )
        if (result is ApiResult.Success) {
            val activeToken = preferences.currentAdminToken()
            if (!activeToken.isNullOrBlank()) {
                preferences.saveAdminSession(activeToken, result.data)
            }
        }
        return result
    }

    suspend fun getDashboard(tanggal: String? = null): ApiResult<DashboardResponseDto> {
        val baseUrl = currentBaseUrl()
        return safeApiCall(
            json = json,
            call = { api.getDashboard(tanggal?.takeIf { it.isNotBlank() }) },
            isOk = { it.ok },
            errorMessage = { it.pesan },
            transform = { dto ->
                dto.copy(recentOrders = dto.recentOrders.map { it.resolveMedia(baseUrl) })
            }
        )
    }

    suspend fun getOrders(
        tanggal: String? = null,
        status: String? = null,
        statusBayar: String? = null,
        query: String? = null
    ): ApiResult<List<OrderWithDetailsDto>> {
        val baseUrl = currentBaseUrl()
        return safeApiCall(
            json = json,
            call = {
                api.getAdminOrders(
                    tanggal = tanggal?.takeIf { it.isNotBlank() },
                    status = status?.takeIf { it.isNotBlank() },
                    statusBayar = statusBayar?.takeIf { it.isNotBlank() },
                    query = query?.takeIf { it.isNotBlank() }
                )
            },
            isOk = { it.ok },
            errorMessage = { it.pesan },
            transform = { dto -> dto.orders.map { it.resolveMedia(baseUrl) } }
        )
    }

    suspend fun verifyOrderPayment(
        orderId: Long,
        aksi: String,
        alasan: String = ""
    ): ApiResult<VerifyPaymentResponseDto> {
        return safeApiCall(
            json = json,
            call = {
                api.verifyOrderPayment(
                    orderId = orderId,
                    request = VerifyPaymentRequestDto(
                        aksi = aksi.trim(),
                        alasan = alasan.trim()
                    )
                )
            },
            isOk = { it.ok },
            errorMessage = { it.pesan },
            transform = { it }
        )
    }

    suspend fun updateOrderStatus(
        orderId: Long,
        status: String
    ): ApiResult<UpdateOrderStatusResponseDto> {
        return safeApiCall(
            json = json,
            call = {
                api.updateOrderStatus(
                    orderId = orderId,
                    request = UpdateOrderStatusRequestDto(status = status.trim())
                )
            },
            isOk = { it.ok },
            errorMessage = { it.pesan },
            transform = { it }
        )
    }

    suspend fun getRecap(
        bulan: String? = null,
        tanggal: String? = null
    ): ApiResult<RecapResponseDto> {
        val baseUrl = currentBaseUrl()
        return safeApiCall(
            json = json,
            call = {
                api.getRecap(
                    bulan = bulan?.takeIf { it.isNotBlank() },
                    tanggal = tanggal?.takeIf { it.isNotBlank() }
                )
            },
            isOk = { it.ok },
            errorMessage = { it.pesan },
            transform = { dto ->
                dto.copy(orders = dto.orders.map { it.resolveMedia(baseUrl) })
            }
        )
    }

    suspend fun getAdminMenu(tanggal: String? = null): ApiResult<CatalogResponseDto> {
        val baseUrl = currentBaseUrl()
        return safeApiCall(
            json = json,
            call = { api.getAdminMenu(tanggal?.takeIf { it.isNotBlank() }) },
            isOk = { it.ok },
            errorMessage = { it.pesan },
            transform = { dto ->
                dto.copy(menus = dto.menus.map { it.resolveMedia(baseUrl) })
            }
        )
    }

    suspend fun saveMenu(request: SaveMenuRequestDto): ApiResult<SaveMenuResponseDto> {
        return safeApiCall(
            json = json,
            call = { api.saveMenu(request) },
            isOk = { it.ok },
            errorMessage = { it.pesan },
            transform = { it }
        )
    }

    suspend fun deleteMenu(menuId: Long): ApiResult<Unit> {
        return safeApiCall(
            json = json,
            call = { api.deleteMenu(menuId) },
            isOk = { it.ok },
            errorMessage = { it.pesan },
            transform = { Unit }
        )
    }

    suspend fun toggleDailyMenu(
        tanggal: String,
        menuId: Long,
        tersedia: Boolean? = null
    ): ApiResult<ToggleMenuResponseDto> {
        return safeApiCall(
            json = json,
            call = {
                api.toggleDailyMenu(
                    ToggleMenuRequestDto(
                        tanggal = tanggal.trim(),
                        menuId = menuId,
                        tersedia = tersedia
                    )
                )
            },
            isOk = { it.ok },
            errorMessage = { it.pesan },
            transform = { it }
        )
    }

    suspend fun uploadImage(category: String, file: File): ApiResult<AdminUploadResponseDto> {
        val baseUrl = currentBaseUrl()
        val bucket = when (category.trim()) {
            "menu" -> "menu"
            "qris" -> "qris"
            "avatar" -> "admin"
            else -> category.trim()
        }
        val categoryBody = category.trim().toRequestBody("text/plain".toMediaType())
        val filePart = file.toImageMultipartPart("file")
        return safeApiCall(
            json = json,
            call = { api.uploadAdminImage(category = categoryBody, file = filePart) },
            isOk = { it.ok },
            errorMessage = { it.pesan },
            transform = { dto ->
                dto.copy(
                    previewUrl = MediaHelper.resolveMediaUrl(dto.previewUrl ?: dto.url, bucket, baseUrl)
                )
            }
        )
    }

    suspend fun getQrisConfig(): ApiResult<StoreConfigDto> {
        val baseUrl = currentBaseUrl()
        return safeApiCall(
            json = json,
            call = { api.getQrisConfig() },
            isOk = { it.ok && it.config != null },
            errorMessage = { it.pesan },
            transform = { dto -> dto.config!!.resolveMedia(baseUrl) }
        )
    }

    suspend fun saveQrisConfig(request: SaveQrisRequestDto): ApiResult<StoreConfigDto> {
        val baseUrl = currentBaseUrl()
        return safeApiCall(
            json = json,
            call = { api.saveQrisConfig(request) },
            isOk = { it.ok && it.config != null },
            errorMessage = { it.pesan },
            transform = { dto -> dto.config!!.resolveMedia(baseUrl) }
        )
    }

    suspend fun getAccounts(): ApiResult<List<AdminUserDto>> {
        val baseUrl = currentBaseUrl()
        return safeApiCall(
            json = json,
            call = { api.getAccounts() },
            isOk = { it.ok },
            errorMessage = { it.pesan },
            transform = { dto -> dto.items.map { it.resolveMedia(baseUrl) } }
        )
    }

    suspend fun createAccount(request: CreateAccountRequestDto): ApiResult<Unit> {
        return safeApiCall(
            json = json,
            call = { api.createAccount(request) },
            isOk = { it.ok },
            errorMessage = { it.pesan },
            transform = { Unit }
        )
    }

    suspend fun deleteAccount(accountId: Long): ApiResult<Unit> {
        return safeApiCall(
            json = json,
            call = { api.deleteAccount(accountId) },
            isOk = { it.ok },
            errorMessage = { it.pesan },
            transform = { Unit }
        )
    }

    suspend fun updateProfile(request: UpdateProfileRequestDto): ApiResult<AdminUserDto> {
        val baseUrl = currentBaseUrl()
        val result = safeApiCall(
            json = json,
            call = { api.updateProfile(request) },
            isOk = { it.ok && it.admin != null },
            errorMessage = { it.pesan },
            transform = { dto -> dto.admin!!.resolveMedia(baseUrl) }
        )
        if (result is ApiResult.Success) {
            val activeToken = preferences.currentAdminToken()
            if (!activeToken.isNullOrBlank()) {
                preferences.saveAdminSession(activeToken, result.data)
            }
        }
        return result
    }

    suspend fun changePassword(passwordLama: String, passwordBaru: String): ApiResult<String> {
        return safeApiCall(
            json = json,
            call = {
                api.changePassword(
                    ChangePasswordRequestDto(
                        passwordLama = passwordLama,
                        passwordBaru = passwordBaru
                    )
                )
            },
            isOk = { it.ok },
            errorMessage = { it.pesan },
            transform = { dto -> dto.pesan ?: "Password berhasil diperbarui." }
        )
    }
}
