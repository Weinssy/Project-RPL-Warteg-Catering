package com.wartegpaksanam.app.core.network

import com.wartegpaksanam.app.data.model.AccountsListResponseDto
import com.wartegpaksanam.app.data.model.AdminMeResponseDto
import com.wartegpaksanam.app.data.model.AdminOrdersResponseDto
import com.wartegpaksanam.app.data.model.AdminUploadResponseDto
import com.wartegpaksanam.app.data.model.BasicOkResponse
import com.wartegpaksanam.app.data.model.CatalogResponseDto
import com.wartegpaksanam.app.data.model.ChangePasswordRequestDto
import com.wartegpaksanam.app.data.model.ConfigResponseDto
import com.wartegpaksanam.app.data.model.CreateAccountRequestDto
import com.wartegpaksanam.app.data.model.CreateOrderRequestDto
import com.wartegpaksanam.app.data.model.CreateOrderResponseDto
import com.wartegpaksanam.app.data.model.CreatePosTransactionRequestDto
import com.wartegpaksanam.app.data.model.CreatePosTransactionResponseDto
import com.wartegpaksanam.app.data.model.DashboardResponseDto
import com.wartegpaksanam.app.data.model.LoginRequestDto
import com.wartegpaksanam.app.data.model.LoginResponseDto
import com.wartegpaksanam.app.data.model.LookupOrdersRequestDto
import com.wartegpaksanam.app.data.model.LookupOrdersResponseDto
import com.wartegpaksanam.app.data.model.OrderDetailResponseDto
import com.wartegpaksanam.app.data.model.PosCatalogResponseDto
import com.wartegpaksanam.app.data.model.PosTransactionsListResponseDto
import com.wartegpaksanam.app.data.model.RecapResponseDto
import com.wartegpaksanam.app.data.model.SaveMenuRequestDto
import com.wartegpaksanam.app.data.model.SaveMenuResponseDto
import com.wartegpaksanam.app.data.model.SaveQrisRequestDto
import com.wartegpaksanam.app.data.model.ToggleMenuRequestDto
import com.wartegpaksanam.app.data.model.ToggleMenuResponseDto
import com.wartegpaksanam.app.data.model.UpdateOrderStatusRequestDto
import com.wartegpaksanam.app.data.model.UpdateOrderStatusResponseDto
import com.wartegpaksanam.app.data.model.UpdateProfileRequestDto
import com.wartegpaksanam.app.data.model.UpdateProfileResponseDto
import com.wartegpaksanam.app.data.model.UploadProofResponseDto
import com.wartegpaksanam.app.data.model.VerifyPaymentRequestDto
import com.wartegpaksanam.app.data.model.VerifyPaymentResponseDto
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface WartegApiService {

    // ========================
    // Pelanggan (Publik)
    // ========================

    @GET("api/catalog")
    suspend fun getCatalog(
        @Query("tanggal") tanggal: String? = null
    ): Response<CatalogResponseDto>

    @GET("api/config")
    suspend fun getStoreConfig(): Response<ConfigResponseDto>

    @POST("api/orders")
    suspend fun createOrder(
        @Body request: CreateOrderRequestDto
    ): Response<CreateOrderResponseDto>

    @POST("api/orders/lookup")
    suspend fun lookupOrders(
        @Body request: LookupOrdersRequestDto
    ): Response<LookupOrdersResponseDto>

    @GET("api/orders/{kode}")
    suspend fun getOrderDetail(
        @Path("kode") kode: String,
        @Query("t") token: String
    ): Response<OrderDetailResponseDto>

    @Multipart
    @POST("api/orders/{kode}/proof")
    suspend fun uploadPaymentProof(
        @Path("kode") kode: String,
        @Part("token") token: RequestBody,
        @Part file: MultipartBody.Part
    ): Response<UploadProofResponseDto>

    // ========================
    // Admin Auth & Profil
    // ========================

    @Headers("X-Client-Platform: android")
    @POST("api/admin/auth/login")
    suspend fun login(
        @Body request: LoginRequestDto
    ): Response<LoginResponseDto>

    @POST("api/admin/auth/logout")
    suspend fun logout(): Response<BasicOkResponse>

    @GET("api/admin/auth/me")
    suspend fun getAdminMe(): Response<AdminMeResponseDto>

    @PATCH("api/admin/profile")
    suspend fun updateProfile(
        @Body request: UpdateProfileRequestDto
    ): Response<UpdateProfileResponseDto>

    @POST("api/admin/profile")
    suspend fun changePassword(
        @Body request: ChangePasswordRequestDto
    ): Response<BasicOkResponse>

    // ========================
    // Admin Operasional & Rekap
    // ========================

    @GET("api/admin/dashboard")
    suspend fun getDashboard(
        @Query("tanggal") tanggal: String? = null
    ): Response<DashboardResponseDto>

    @GET("api/admin/orders")
    suspend fun getAdminOrders(
        @Query("tanggal") tanggal: String? = null,
        @Query("status") status: String? = null,
        @Query("status_bayar") statusBayar: String? = null,
        @Query("q") query: String? = null
    ): Response<AdminOrdersResponseDto>

    @POST("api/admin/orders/{id}/verify")
    suspend fun verifyOrderPayment(
        @Path("id") orderId: Long,
        @Body request: VerifyPaymentRequestDto
    ): Response<VerifyPaymentResponseDto>

    @PATCH("api/admin/orders/{id}/status")
    suspend fun updateOrderStatus(
        @Path("id") orderId: Long,
        @Body request: UpdateOrderStatusRequestDto
    ): Response<UpdateOrderStatusResponseDto>

    @GET("api/admin/recap")
    suspend fun getRecap(
        @Query("bulan") bulan: String? = null,
        @Query("tanggal") tanggal: String? = null
    ): Response<RecapResponseDto>

    // ========================
    // Admin Menu & Upload
    // ========================

    @GET("api/admin/menu")
    suspend fun getAdminMenu(
        @Query("tanggal") tanggal: String? = null
    ): Response<CatalogResponseDto>

    @POST("api/admin/menu")
    suspend fun saveMenu(
        @Body request: SaveMenuRequestDto
    ): Response<SaveMenuResponseDto>

    @DELETE("api/admin/menu")
    suspend fun deleteMenu(
        @Query("id") menuId: Long
    ): Response<BasicOkResponse>

    @PATCH("api/admin/menu/toggle")
    suspend fun toggleDailyMenu(
        @Body request: ToggleMenuRequestDto
    ): Response<ToggleMenuResponseDto>

    @Multipart
    @POST("api/admin/upload")
    suspend fun uploadAdminImage(
        @Part("category") category: RequestBody,
        @Part file: MultipartBody.Part
    ): Response<AdminUploadResponseDto>

    // ========================
    // Owner: QRIS & Akun Staf
    // ========================

    @GET("api/admin/qris")
    suspend fun getQrisConfig(): Response<ConfigResponseDto>

    @POST("api/admin/qris")
    suspend fun saveQrisConfig(
        @Body request: SaveQrisRequestDto
    ): Response<ConfigResponseDto>

    @GET("api/admin/accounts")
    suspend fun getAccounts(): Response<AccountsListResponseDto>

    @POST("api/admin/accounts")
    suspend fun createAccount(
        @Body request: CreateAccountRequestDto
    ): Response<BasicOkResponse>

    @DELETE("api/admin/accounts")
    suspend fun deleteAccount(
        @Query("id") accountId: Long
    ): Response<BasicOkResponse>

    // ========================
    // Admin: Kasir Harian (Fast POS)
    // ========================

    @GET("api/admin/pos/catalog")
    suspend fun getPosCatalog(): Response<PosCatalogResponseDto>

    @GET("api/admin/pos/transactions")
    suspend fun getPosTransactions(
        @Query("tanggal") tanggal: String? = null
    ): Response<PosTransactionsListResponseDto>

    @POST("api/admin/pos/transactions")
    suspend fun createPosTransaction(
        @Body request: CreatePosTransactionRequestDto
    ): Response<CreatePosTransactionResponseDto>
}
