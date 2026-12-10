package com.wartegpaksanam.app.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.wartegpaksanam.app.BuildConfig
import com.wartegpaksanam.app.core.network.DynamicBaseUrlInterceptor
import com.wartegpaksanam.app.core.network.defaultWartegJson
import com.wartegpaksanam.app.data.model.AdminUserDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

private val Context.wartegDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "warteg_user_preferences"
)

@Serializable
data class StoredAdminSession(
    val token: String,
    val admin: AdminUserDto
)

@Serializable
data class CartDraftState(
    val quantities: Map<Long, Int> = emptyMap(),
    val tanggalAmbil: String? = null,
    val jamAmbil: String? = null,
    val namaPelanggan: String = "",
    val noWa: String = "",
    val catatan: String = ""
)

@Serializable
data class SavedCustomerOrderRef(
    val kode: String,
    val tokenNota: String,
    val noWa: String,
    val savedAtEpochMs: Long = System.currentTimeMillis()
)

@Serializable
data class SavedCustomerHistory(
    val lastNoWa: String = "",
    val orders: List<SavedCustomerOrderRef> = emptyList()
)

class UserPreferencesDataStore internal constructor(
    private val dataStore: DataStore<Preferences>,
    private val json: Json = defaultWartegJson(),
    defaultBaseUrl: String = BuildConfig.DEFAULT_BASE_URL,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {

    constructor(context: Context, json: Json = defaultWartegJson()) : this(
        dataStore = context.applicationContext.wartegDataStore,
        json = json
    )

    private val normalizedDefaultBaseUrl: String = DynamicBaseUrlInterceptor.normalizeBaseUrl(
        rawUrl = defaultBaseUrl,
        fallbackUrl = BuildConfig.DEFAULT_BASE_URL
    )

    private val baseUrlLock = Any()
    private val baseUrlWriteMutex = Mutex()
    private val baseUrlVersion = AtomicLong(0L)

    @Volatile
    private var cachedBaseUrl: String? = null

    private val sessionLock = Any()
    private val sessionWriteMutex = Mutex()
    private val sessionVersion = AtomicLong(0L)

    @Volatile
    private var cachedAdminToken: String? = null

    @Volatile
    private var sessionInitialized: Boolean = false

    val baseUrlFlow: Flow<String> = dataStore.data.map { prefs ->
        val raw = prefs[KEY_BASE_URL].orEmpty()
        if (raw.isBlank()) {
            normalizedDefaultBaseUrl
        } else {
            runCatching {
                DynamicBaseUrlInterceptor.normalizeBaseUrl(raw, normalizedDefaultBaseUrl)
            }.getOrDefault(normalizedDefaultBaseUrl)
        }
    }

    val adminSessionFlow: Flow<StoredAdminSession?> = dataStore.data.map { prefs ->
        val encoded = prefs[KEY_ADMIN_SESSION] ?: return@map null
        runCatching {
            json.decodeFromString(StoredAdminSession.serializer(), encoded)
        }.getOrNull()?.takeIf { it.token.isNotBlank() }
    }

    val cartDraftFlow: Flow<CartDraftState> = dataStore.data.map { prefs ->
        val encoded = prefs[KEY_CART_DRAFT] ?: return@map CartDraftState()
        runCatching {
            json.decodeFromString(CartDraftState.serializer(), encoded)
        }.getOrDefault(CartDraftState())
    }

    val savedOrdersFlow: Flow<SavedCustomerHistory> = dataStore.data.map { prefs ->
        val encoded = prefs[KEY_SAVED_ORDERS] ?: return@map SavedCustomerHistory()
        runCatching {
            json.decodeFromString(SavedCustomerHistory.serializer(), encoded)
        }.getOrDefault(SavedCustomerHistory())
    }

    init {
        scope.launch {
            val ver = baseUrlVersion.get()
            val initial = runCatching { baseUrlFlow.first() }.getOrDefault(normalizedDefaultBaseUrl)
            synchronized(baseUrlLock) {
                if (baseUrlVersion.get() == ver && cachedBaseUrl == null) {
                    cachedBaseUrl = initial
                }
            }
        }
        scope.launch {
            val ver = sessionVersion.get()
            val initial = runCatching { adminSessionFlow.first() }.getOrNull()
            synchronized(sessionLock) {
                if (sessionVersion.get() == ver && !sessionInitialized) {
                    cachedAdminToken = initial?.token
                    sessionInitialized = true
                }
            }
        }
    }

    fun currentBaseUrl(): String {
        cachedBaseUrl?.let { return it }
        val ver = baseUrlVersion.get()
        val loaded = runCatching {
            runBlocking(Dispatchers.IO) { baseUrlFlow.first() }
        }.getOrDefault(normalizedDefaultBaseUrl)
        synchronized(baseUrlLock) {
            if (baseUrlVersion.get() == ver && cachedBaseUrl == null) {
                cachedBaseUrl = loaded
            }
            return cachedBaseUrl ?: loaded
        }
    }

    fun currentAdminToken(): String? {
        if (sessionInitialized) return cachedAdminToken
        val ver = sessionVersion.get()
        val loaded = runCatching {
            runBlocking(Dispatchers.IO) { adminSessionFlow.first() }
        }.getOrNull()
        synchronized(sessionLock) {
            if (sessionVersion.get() == ver && !sessionInitialized) {
                cachedAdminToken = loaded?.token
                sessionInitialized = true
            }
            return cachedAdminToken
        }
    }

    suspend fun setBaseUrl(url: String) {
        val normalized = DynamicBaseUrlInterceptor.normalizeBaseUrl(url, normalizedDefaultBaseUrl)
        baseUrlWriteMutex.withLock {
            baseUrlVersion.incrementAndGet()
            dataStore.edit { prefs ->
                prefs[KEY_BASE_URL] = normalized
            }
            synchronized(baseUrlLock) {
                cachedBaseUrl = normalized
            }
        }
    }

    suspend fun saveAdminSession(token: String, admin: AdminUserDto) {
        val cleanToken = token.trim()
        require(cleanToken.isNotEmpty()) { "Token sesi admin tidak boleh kosong." }
        val session = StoredAdminSession(token = cleanToken, admin = admin)
        val encoded = json.encodeToString(StoredAdminSession.serializer(), session)
        sessionWriteMutex.withLock {
            sessionVersion.incrementAndGet()
            dataStore.edit { prefs ->
                prefs[KEY_ADMIN_SESSION] = encoded
            }
            synchronized(sessionLock) {
                cachedAdminToken = cleanToken
                sessionInitialized = true
            }
        }
    }

    suspend fun clearAdminSession() {
        sessionWriteMutex.withLock {
            sessionVersion.incrementAndGet()
            dataStore.edit { prefs ->
                prefs.remove(KEY_ADMIN_SESSION)
            }
            synchronized(sessionLock) {
                cachedAdminToken = null
                sessionInitialized = true
            }
        }
    }

    suspend fun saveCartDraft(draft: CartDraftState) {
        val cleaned = draft.copy(
            quantities = draft.quantities.filterValues { it > 0 }
        )
        val encoded = json.encodeToString(CartDraftState.serializer(), cleaned)
        dataStore.edit { prefs ->
            prefs[KEY_CART_DRAFT] = encoded
        }
    }

    suspend fun clearCart() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_CART_DRAFT)
        }
    }

    suspend fun recordCustomerOrder(noWa: String, kode: String, tokenNota: String) {
        val cleanWa = noWa.trim()
        val cleanKode = kode.trim().uppercase(Locale.ROOT)
        val cleanToken = tokenNota.trim()
        if (cleanKode.isEmpty() || cleanToken.isEmpty()) return

        dataStore.edit { prefs ->
            val current = prefs[KEY_SAVED_ORDERS]?.let { raw ->
                runCatching {
                    json.decodeFromString(SavedCustomerHistory.serializer(), raw)
                }.getOrNull()
            } ?: SavedCustomerHistory()

            val updatedRef = SavedCustomerOrderRef(
                kode = cleanKode,
                tokenNota = cleanToken,
                noWa = cleanWa.ifEmpty { current.lastNoWa }
            )

            val deduplicated = buildList {
                add(updatedRef)
                current.orders
                    .filterNot { it.kode.equals(cleanKode, ignoreCase = true) }
                    .take(MAX_SAVED_ORDERS - 1)
                    .forEach { add(it) }
            }

            val updatedHistory = SavedCustomerHistory(
                lastNoWa = cleanWa.ifEmpty { current.lastNoWa },
                orders = deduplicated
            )
            prefs[KEY_SAVED_ORDERS] = json.encodeToString(
                SavedCustomerHistory.serializer(),
                updatedHistory
            )
        }
    }

    companion object {
        private const val MAX_SAVED_ORDERS = 30
        private val KEY_BASE_URL = stringPreferencesKey("base_url")
        private val KEY_ADMIN_SESSION = stringPreferencesKey("admin_session")
        private val KEY_CART_DRAFT = stringPreferencesKey("cart_draft")
        private val KEY_SAVED_ORDERS = stringPreferencesKey("saved_orders")
    }
}
