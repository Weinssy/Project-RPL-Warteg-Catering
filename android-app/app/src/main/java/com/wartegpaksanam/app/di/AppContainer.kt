package com.wartegpaksanam.app.di

import android.content.Context
import com.wartegpaksanam.app.BuildConfig
import com.wartegpaksanam.app.core.datastore.UserPreferencesDataStore
import com.wartegpaksanam.app.core.network.AuthInterceptor
import com.wartegpaksanam.app.core.network.DynamicBaseUrlInterceptor
import com.wartegpaksanam.app.core.network.WartegApiService
import com.wartegpaksanam.app.core.network.defaultWartegJson
import com.wartegpaksanam.app.data.repository.AdminRepository
import com.wartegpaksanam.app.data.repository.CustomerRepository
import com.wartegpaksanam.app.data.repository.PosRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {

    val json: Json = defaultWartegJson()

    val preferences: UserPreferencesDataStore = UserPreferencesDataStore(
        context = context.applicationContext,
        json = json
    )

    private val _onUnauthorizedFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 16)
    val onUnauthorizedFlow: SharedFlow<Unit> = _onUnauthorizedFlow.asSharedFlow()

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(
            DynamicBaseUrlInterceptor { preferences.currentBaseUrl() }
        )
        .addInterceptor(
            AuthInterceptor(
                tokenProvider = { preferences.currentAdminToken() },
                onUnauthorized = {
                    preferences.clearAdminSession()
                    _onUnauthorizedFlow.tryEmit(Unit)
                }
            )
        )
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BASIC
                        redactHeader("Authorization")
                    }
                )
            }
        }
        .build()

    val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl(PLACEHOLDER_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    val apiService: WartegApiService = retrofit.create(WartegApiService::class.java)

    val customerRepository: CustomerRepository = CustomerRepository(
        api = apiService,
        preferences = preferences,
        json = json
    )

    val adminRepository: AdminRepository = AdminRepository(
        api = apiService,
        preferences = preferences,
        json = json
    )

    val posRepository: PosRepository = PosRepository(
        api = apiService,
        preferences = preferences,
        json = json
    )

    companion object {
        private const val PLACEHOLDER_BASE_URL = "https://placeholder.warteg.local/"
    }
}
