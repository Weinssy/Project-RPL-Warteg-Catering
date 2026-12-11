package com.wartegpaksanam.app.feature.admin

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.wartegpaksanam.app.core.datastore.UserPreferencesDataStore
import com.wartegpaksanam.app.core.network.DynamicBaseUrlInterceptor
import com.wartegpaksanam.app.core.network.WartegApiService
import com.wartegpaksanam.app.core.network.defaultWartegJson
import com.wartegpaksanam.app.data.model.AdminUserDto
import com.wartegpaksanam.app.data.repository.AdminRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class AdminManageRulesTest {

    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    private val mainDispatcher = UnconfinedTestDispatcher()
    private val viewModelStore = ViewModelStore()
    private lateinit var server: MockWebServer
    private lateinit var dataStoreScope: CoroutineScope
    private lateinit var preferences: UserPreferencesDataStore
    private lateinit var adminRepository: AdminRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        server = MockWebServer().apply { start() }
        val json = defaultWartegJson()
        dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStoreFile = File(tempFolder.root, "admin_manage_test_prefs.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { dataStoreFile }
        )
        val baseUrl = server.url("/").toString().trimEnd('/')
        preferences = UserPreferencesDataStore(
            dataStore = dataStore,
            json = json,
            defaultBaseUrl = baseUrl,
            scope = dataStoreScope
        )
        val client = OkHttpClient.Builder()
            .addInterceptor(DynamicBaseUrlInterceptor { preferences.currentBaseUrl() })
            .build()
        val api = Retrofit.Builder()
            .baseUrl("https://placeholder.warteg.local/")
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(WartegApiService::class.java)

        adminRepository = AdminRepository(api = api, preferences = preferences, json = json)
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        runBlocking { dataStoreScope.coroutineContext[Job]?.cancelAndJoin() }
        server.shutdown()
        Dispatchers.resetMain()
    }

    private inline fun <reified T : ViewModel> trackVm(crossinline create: () -> T): T {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <V : ViewModel> create(modelClass: Class<V>): V = create() as V
        }
        return ViewModelProvider(
            viewModelStore,
            factory
        )["vm_${T::class.java.name}_${System.nanoTime()}", T::class.java]
    }

    private fun sampleUser(id: Long = 1L, role: String = "admin"): AdminUserDto = AdminUserDto(
        id = id,
        username = "staf$id",
        nama = "Staf $id",
        role = role,
        jabatan = "Kasir",
        email = "staf$id@warteg.id",
        noHp = "08123456789"
    )

    @Test
    fun `owner guard rejects null and non-owner roles and handles hydration state`() {
        assertFalse(isOwnerAdmin(null))
        assertFalse(isOwnerAdmin(sampleUser(role = "admin")))
        assertTrue(isOwnerAdmin(sampleUser(role = "owner")))
        assertTrue(isOwnerAdmin(sampleUser(role = "Owner")))

        assertEquals(
            OwnerAccessState.LOADING,
            resolveOwnerAccessState(admin = null, isSessionHydrated = false)
        )
        assertEquals(
            OwnerAccessState.DENIED,
            resolveOwnerAccessState(admin = null, isSessionHydrated = true)
        )
        assertEquals(
            OwnerAccessState.DENIED,
            resolveOwnerAccessState(admin = sampleUser(role = "admin"), isSessionHydrated = true)
        )
        assertEquals(
            OwnerAccessState.GRANTED,
            resolveOwnerAccessState(admin = sampleUser(role = "owner"), isSessionHydrated = false)
        )
        assertEquals(
            OwnerAccessState.GRANTED,
            resolveOwnerAccessState(admin = sampleUser(role = "owner"), isSessionHydrated = true)
        )
    }

    @Test
    fun `validateMenuForm enforces name, price, category, stock bounds 0 to 120, and optional date`() {
        assertFalse(validateMenuForm("A", "", "20000", "paket a", "10").valid)
        assertFalse(validateMenuForm("Ayam Bakar", "", "0", "paket a", "10").valid)
        assertFalse(validateMenuForm("Ayam Bakar", "", "-5000", "paket a", "10").valid)
        assertFalse(validateMenuForm("Ayam Bakar", "", "20000", "minuman", "10").valid)
        assertFalse(validateMenuForm("Ayam Bakar", "", "20000", "paket a", "-1").valid)
        assertFalse(validateMenuForm("Ayam Bakar", "", "20000", "paket a", "121").valid)
        assertFalse(validateMenuForm("Ayam Bakar", "", "20000", "paket a", "50", "12-10-2026").valid)

        val validOptionalStock = validateMenuForm("Ayam Bakar", "Lauk spesial", "25000", "paket a", "")
        assertTrue(validOptionalStock.valid)
        assertEquals(25000, validOptionalStock.parsedHarga)
        assertNull(validOptionalStock.parsedStok)

        val validBoundaryZero = validateMenuForm("Sayur Asem", "", "8000", "sayur", "0", "2026-12-11")
        assertTrue(validBoundaryZero.valid)
        assertEquals(0, validBoundaryZero.parsedStok)

        val validBoundaryMax = validateMenuForm("Nasi Putih", "", "6000", "nasi", "120", "2026-12-11")
        assertTrue(validBoundaryMax.valid)
        assertEquals(120, validBoundaryMax.parsedStok)

        MENU_CATEGORIES.forEach { cat ->
            assertTrue(validateMenuForm("Menu $cat", "", "15000", cat, "30").valid)
        }
    }

    @Test
    fun `validateQrisConfigForm enforces merchant, nmid, instruction, and batasBayarJam 1 to 72`() {
        assertFalse(validateQrisConfigForm("A", "ID123", "Instruksi pembayaran lengkap.", "24").valid)
        assertFalse(validateQrisConfigForm("Warteg", "ID", "Instruksi pembayaran lengkap.", "24").valid)
        assertFalse(validateQrisConfigForm("Warteg", "ID123", "Pendek", "24").valid)
        assertFalse(validateQrisConfigForm("Warteg", "ID123", "Instruksi pembayaran lengkap.", "0").valid)
        assertFalse(validateQrisConfigForm("Warteg", "ID123", "Instruksi pembayaran lengkap.", "73").valid)
        assertFalse(validateQrisConfigForm("Warteg", "ID123", "Instruksi pembayaran lengkap.", "abc").valid)

        val minBound = validateQrisConfigForm("Warteg Pak Sanam", "ID1024001", "Scan QRIS lalu unggah bukti transfer.", "1")
        assertTrue(minBound.valid)
        assertEquals(1, minBound.parsedBatasJam)

        val maxBound = validateQrisConfigForm("Warteg Pak Sanam", "ID1024001", "Scan QRIS lalu unggah bukti transfer.", "72")
        assertTrue(maxBound.valid)
        assertEquals(72, maxBound.parsedBatasJam)
    }

    @Test
    fun `account creation, self-delete guard, profile, and password confirmation rules work as expected`() {
        assertFalse(validateCreateAccountForm("ab", "Nama Lengkap", "secret123", "admin").valid)
        assertFalse(validateCreateAccountForm("kasir1", "A", "secret123", "admin").valid)
        assertFalse(validateCreateAccountForm("kasir1", "Kasir Satu", "12345", "admin").valid)
        assertFalse(validateCreateAccountForm("kasir1", "Kasir Satu", "secret123", "superadmin").valid)
        assertTrue(validateCreateAccountForm("kasir1", "Kasir Satu", "secret123", "admin").valid)
        assertTrue(validateCreateAccountForm("owner2", "Owner Dua", "secret123", "owner").valid)

        assertFalse(canDeleteAccount(targetAccountId = 0L, currentAdminId = 1L).valid)
        assertFalse(canDeleteAccount(targetAccountId = 7L, currentAdminId = 7L).valid)
        assertTrue(canDeleteAccount(targetAccountId = 8L, currentAdminId = 7L).valid)

        assertFalse(validateProfileForm("A", "admin", "", "", "").valid)
        assertFalse(validateProfileForm("Pak Sanam", "ab", "", "", "").valid)
        assertTrue(validateProfileForm("Pak Sanam", "paksanam", "Pemilik", "pak@warteg.id", "085783423626").valid)

        assertFalse(validateChangePasswordForm("", "baru123", "baru123").valid)
        assertFalse(validateChangePasswordForm("lama123", "12345", "12345").valid)
        assertFalse(validateChangePasswordForm("lama123", "baru123", "beda123").valid)
        assertTrue(validateChangePasswordForm("lama123", "baru123", "baru123").valid)
    }

    @Test
    fun `QrisSettingsViewModel blocks requests when logged in as non-owner`() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                MockResponse().setResponseCode(500)
        }

        preferences.saveAdminSession("token-admin", sampleUser(id = 2L, role = "admin"))
        val adminVm = trackVm { QrisSettingsViewModel(adminRepository) }
        val hydrated = withTimeout(3_000L) {
            adminVm.uiState.first { it.isSessionHydrated }
        }
        assertEquals(0, server.requestCount)
        assertEquals(
            OwnerAccessState.DENIED,
            resolveOwnerAccessState(hydrated.sessionAdmin, hydrated.isSessionHydrated)
        )
        adminVm.saveConfig()
        assertEquals("Akses Khusus Owner.", adminVm.uiState.value.errorMessage)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `QrisSettingsViewModel loads config when owner session is active`() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when (request.path) {
                    "/api/admin/qris" -> MockResponse()
                        .setResponseCode(200)
                        .setBody(
                            """
                            {
                              "ok": true,
                              "config": {
                                "qris_gambar": "qris.png",
                                "qris_gambar_url": "/uploads/qris/qris.png",
                                "qris_nama_merchant": "Warteg Pak Sanam",
                                "qris_nmid": "ID1024001",
                                "qris_instruksi": "Scan QRIS dan unggah bukti.",
                                "batas_bayar_jam": 24
                              }
                            }
                            """.trimIndent()
                        )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        preferences.saveAdminSession("token-owner", sampleUser(id = 1L, role = "owner"))
        val ownerVm = trackVm { QrisSettingsViewModel(adminRepository) }
        val loaded = withTimeout(3_000L) {
            ownerVm.uiState.first { it.configLoaded }
        }
        assertTrue(loaded.configLoaded)
        assertEquals("Warteg Pak Sanam", loaded.namaMerchant)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `AkunViewModel prevents deleting currently logged in owner account`() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when (request.path) {
                    "/api/admin/accounts" -> MockResponse()
                        .setResponseCode(200)
                        .setBody(
                            """
                            {
                              "ok": true,
                              "items": [
                                {"id": 1, "username": "owner", "nama": "Pak Sanam", "role": "owner"},
                                {"id": 2, "username": "kasir1", "nama": "Kasir Satu", "role": "admin"}
                              ]
                            }
                            """.trimIndent()
                        )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val currentOwner = sampleUser(id = 1L, role = "owner")
        preferences.saveAdminSession("token-owner", currentOwner)
        val akunVm = trackVm { AkunViewModel(adminRepository) }
        val loaded = withTimeout(3_000L) {
            akunVm.uiState.first { it.isSessionHydrated && !it.isLoading && it.accounts.size == 2 }
        }

        assertEquals(2, loaded.accounts.size)
        akunVm.requestDeleteAccount(loaded.accounts.first { it.id == 1L })
        assertNull(akunVm.uiState.value.deletingAccount)
        assertEquals(
            "Akun yang sedang aktif login tidak dapat dihapus.",
            akunVm.uiState.value.feedbackMessage
        )
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `ProfilViewModel saveProfile updates stored adminSessionFlow`() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when {
                    request.path == "/api/admin/auth/me" -> MockResponse()
                        .setResponseCode(200)
                        .setBody(
                            """
                            {
                              "ok": true,
                              "admin": {
                                "id": 1,
                                "username": "owner",
                                "nama": "Pak Sanam",
                                "role": "owner",
                                "jabatan": "Owner",
                                "email": "owner@warteg.id",
                                "no_hp": "085783423626",
                                "foto": ""
                              }
                            }
                            """.trimIndent()
                        )
                    request.path == "/api/admin/profile" && request.method == "PATCH" -> MockResponse()
                        .setResponseCode(200)
                        .setBody(
                            """
                            {
                              "ok": true,
                              "admin": {
                                "id": 1,
                                "username": "owner",
                                "nama": "H. Sanam Jaya",
                                "role": "owner",
                                "jabatan": "Pemilik Utama",
                                "email": "owner@warteg.id",
                                "no_hp": "085783423626",
                                "foto": ""
                              }
                            }
                            """.trimIndent()
                        )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        preferences.saveAdminSession("token-owner", sampleUser(id = 1L, role = "owner"))
        val profilVm = trackVm { ProfilViewModel(adminRepository) }
        withTimeout(3_000L) {
            profilVm.uiState.first { !it.isLoading && it.nama.isNotBlank() }
        }

        profilVm.onNamaChange("H. Sanam Jaya")
        profilVm.onJabatanChange("Pemilik Utama")
        profilVm.saveProfile()
        val stored = withTimeout(3_000L) {
            preferences.adminSessionFlow.first { it?.admin?.nama == "H. Sanam Jaya" }
        }
        assertEquals("H. Sanam Jaya", stored?.admin?.nama)
        assertEquals("Pemilik Utama", stored?.admin?.jabatan)
    }
}
