package com.wartegpaksanam.app.feature.admin

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.wartegpaksanam.app.core.datastore.UserPreferencesDataStore
import com.wartegpaksanam.app.core.network.DynamicBaseUrlInterceptor
import com.wartegpaksanam.app.core.network.WartegApiService
import com.wartegpaksanam.app.core.network.defaultWartegJson
import com.wartegpaksanam.app.core.util.WaAdminEvent
import com.wartegpaksanam.app.data.model.OrderWithDetailsDto
import com.wartegpaksanam.app.data.repository.AdminRepository
import com.wartegpaksanam.app.data.repository.PosRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class AdminRulesTest {

    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    private val jakartaClock: Clock = Clock.fixed(
        Instant.parse("2026-12-09T03:00:00Z"), // 2026-12-09 10:00 WIB
        ZoneId.of("Asia/Jakarta")
    )

    private val mainDispatcher = UnconfinedTestDispatcher()
    private val viewModelStore = ViewModelStore()
    private lateinit var server: MockWebServer
    private lateinit var dataStoreScope: CoroutineScope
    private lateinit var preferences: UserPreferencesDataStore
    private lateinit var adminRepository: AdminRepository
    private lateinit var posRepository: PosRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        server = MockWebServer().apply { start() }
        val json = defaultWartegJson()
        dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStoreFile = File(tempFolder.root, "admin_test_prefs.preferences_pb")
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
        posRepository = PosRepository(api = api, preferences = preferences, json = json)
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

    private fun sampleOrder(
        status: String = "Menunggu Konfirmasi",
        statusBayar: String = "menunggu_verifikasi",
        buktiBayar: String? = null,
        buktiBayarUrl: String? = null
    ): OrderWithDetailsDto = OrderWithDetailsDto(
        id = 101L,
        kode = "WP-20261210-001",
        namaPelanggan = "Budi Santoso",
        noWa = "081234567890",
        tanggalAmbil = "2026-12-11",
        jamAmbil = "11:00",
        totalBox = 20,
        totalHarga = 500_000,
        diskon = 0,
        nominalBayar = 500_000,
        status = status,
        statusBayar = statusBayar,
        buktiBayar = buktiBayar,
        buktiBayarUrl = buktiBayarUrl,
        dibuatPada = "2026-12-10T08:00:00Z"
    )

    @Test
    fun `canApprovePayment returns false when buktiBayarUrl is null or blank`() {
        assertFalse(canApprovePayment(sampleOrder(buktiBayarUrl = null)))
        assertFalse(canApprovePayment(sampleOrder(buktiBayarUrl = "")))
        assertFalse(canApprovePayment(sampleOrder(buktiBayarUrl = "   ")))
    }

    @Test
    fun `canApprovePayment returns true only when buktiBayarUrl is non-null and non-blank`() {
        assertTrue(
            canApprovePayment(
                sampleOrder(buktiBayarUrl = "https://project-rpl-warteg-catering.vercel.app/uploads/bukti-101.jpg")
            )
        )
    }

    @Test
    fun `validNextKitchenStatuses rejects Sedang Dimasak when unpaid and never emits Dikonfirmasi`() {
        val unpaidTransitions = validNextKitchenStatuses(
            currentStatus = "Menunggu Konfirmasi",
            isPaid = false
        )
        assertFalse(unpaidTransitions.contains("Sedang Dimasak"))
        assertFalse(unpaidTransitions.contains("Dikonfirmasi"))
        assertTrue(unpaidTransitions.contains("Dibatalkan"))
    }

    @Test
    fun `validNextKitchenStatuses exposes valid RPC transitions when paid`() {
        val fromPending = validNextKitchenStatuses("Menunggu Konfirmasi", isPaid = true)
        assertEquals(
            listOf("Sedang Dimasak", "Siap Diambil", "Selesai", "Dibatalkan"),
            fromPending
        )
        assertFalse(fromPending.contains("Dikonfirmasi"))

        val fromCooking = validNextKitchenStatuses("Sedang Dimasak", isPaid = true)
        assertEquals(
            listOf("Siap Diambil", "Selesai", "Dibatalkan"),
            fromCooking
        )

        val fromReady = validNextKitchenStatuses("Siap Diambil", isPaid = true)
        assertEquals(
            listOf("Selesai", "Dibatalkan"),
            fromReady
        )
    }

    @Test
    fun `validNextKitchenStatuses returns empty for terminal states and never emits Dikonfirmasi even on legacy input`() {
        assertEquals(emptyList<String>(), validNextKitchenStatuses("Selesai", isPaid = true))
        assertEquals(emptyList<String>(), validNextKitchenStatuses("Dibatalkan", isPaid = true))
        assertEquals(emptyList<String>(), validNextKitchenStatuses("Selesai", isPaid = false))

        val legacyInput = validNextKitchenStatuses("Dikonfirmasi", isPaid = true)
        assertFalse(legacyInput.contains("Dikonfirmasi"))
        assertTrue(legacyInput.contains("Sedang Dimasak"))
    }

    @Test
    fun `resolveWaEventForOrder returns null for unpaid, unverified, expired, and cancelled orders`() {
        assertNull(resolveWaEventForOrder(sampleOrder(status = "Menunggu Konfirmasi", statusBayar = "belum_bayar")))
        assertNull(resolveWaEventForOrder(sampleOrder(status = "Menunggu Konfirmasi", statusBayar = "belum_dibayar")))
        assertNull(resolveWaEventForOrder(sampleOrder(status = "Menunggu Konfirmasi", statusBayar = "menunggu_verifikasi")))
        assertNull(resolveWaEventForOrder(sampleOrder(status = "Menunggu Konfirmasi", statusBayar = "kedaluwarsa")))
        assertNull(resolveWaEventForOrder(sampleOrder(status = "Dibatalkan", statusBayar = "berhasil")))
        assertNull(resolveWaEventForOrder(sampleOrder(status = "Dibatalkan", statusBayar = "ditolak")))
        assertNull(resolveWaEventForOrder(sampleOrder(status = "Dibatalkan", statusBayar = "menunggu_verifikasi")))
    }

    @Test
    fun `resolveWaEventForOrder returns accurate event for rejected and paid kitchen statuses`() {
        assertEquals(
            WaAdminEvent.DITOLAK,
            resolveWaEventForOrder(sampleOrder(status = "Menunggu Konfirmasi", statusBayar = "ditolak"))
        )
        assertEquals(
            WaAdminEvent.LUNAS,
            resolveWaEventForOrder(sampleOrder(status = "Menunggu Konfirmasi", statusBayar = "berhasil"))
        )
        assertEquals(
            WaAdminEvent.DIMASAK,
            resolveWaEventForOrder(sampleOrder(status = "Sedang Dimasak", statusBayar = "berhasil"))
        )
        assertEquals(
            WaAdminEvent.SIAP_DIAMBIL,
            resolveWaEventForOrder(sampleOrder(status = "Siap Diambil", statusBayar = "lunas"))
        )
        assertEquals(
            WaAdminEvent.SELESAI,
            resolveWaEventForOrder(sampleOrder(status = "Selesai", statusBayar = "berhasil"))
        )
    }

    @Test
    fun `DashboardViewModel clears stale dashboard when switching to a new date fails but keeps cache on same date refresh error`() {
        var failTargetDate = false
        var failAll = false

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                if (path.startsWith("/api/admin/pos/transactions")) {
                    return MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"ok":true,"tanggal":"2026-12-09","summary":{"jumlah_transaksi":1,"total_item":2,"omzet_tunai":30000,"omzet_qris":0,"total_omzet":30000},"transactions":[]}""")
                }
                if (path.startsWith("/api/admin/dashboard")) {
                    if (failAll || (failTargetDate && path.contains("tanggal=2026-12-12"))) {
                        return MockResponse()
                            .setResponseCode(500)
                            .setBody("""{"ok":false,"pesan":"Gagal memuat tanggal baru."}""")
                    }
                    val tgl = if (path.contains("tanggal=2026-12-12")) "2026-12-12" else "2026-12-10"
                    return MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"ok":true,"tanggal":"$tgl","stats":{"kapasitas_harian":120,"box_dipesan":40,"sisa_kuota":80,"persen_kuota":33,"total_stok_aktif":100,"menu_aktif_count":5,"menunggu_verifikasi":2},"recent_orders":[]}""")
                }
                return MockResponse().setResponseCode(404)
            }
        }

        val vm = trackVm { DashboardViewModel(adminRepository, posRepository, jakartaClock) }
        waitUntil { !vm.uiState.value.isLoading }

        assertEquals("2026-12-10", vm.uiState.value.dashboard?.tanggal)
        assertEquals(40, vm.uiState.value.dashboard?.stats?.boxDipesan)

        // Refresh same date fails -> cached data for 2026-12-10 is preserved
        failAll = true
        vm.refresh()
        waitUntil { !vm.uiState.value.isLoading }
        assertNotNull(vm.uiState.value.dashboard)
        assertEquals("2026-12-10", vm.uiState.value.dashboard?.tanggal)
        assertNotNull(vm.uiState.value.errorMessage)

        // Switching to a new date fails -> stale 2026-12-10 dashboard must be cleared (null)
        failAll = false
        failTargetDate = true
        vm.selectDate("2026-12-12")
        waitUntil { !vm.uiState.value.isLoading }
        assertEquals("2026-12-12", vm.uiState.value.tanggal)
        assertNull(vm.uiState.value.dashboard)
        assertNotNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun `RekapViewModel clears stale recap and posTransactions when switching to a new date fails`() {
        var failDate = false
        var failSameDateRefresh = false

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                if (path.startsWith("/api/admin/recap")) {
                    if (failSameDateRefresh || (failDate && path.contains("tanggal=2026-12-15"))) {
                        return MockResponse()
                            .setResponseCode(500)
                            .setBody("""{"ok":false,"pesan":"Gagal memuat rekap."}""")
                    }
                    return MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"ok":true,"bulan":"2026-12","tanggal":"2026-12-10","kapasitas_harian":120,"calendar":{},"summary":{"total_box":25,"sisa_kuota":95,"jumlah_pesanan":1,"total_omzet":500000},"menu_recap":[],"orders":[],"pos_summary":{"jumlah_transaksi":0,"total_item":0,"omzet_tunai":0,"omzet_qris":0,"total_omzet":0}}""")
                }
                if (path.startsWith("/api/admin/pos/transactions")) {
                    if (failSameDateRefresh || (failDate && path.contains("tanggal=2026-12-15"))) {
                        return MockResponse()
                            .setResponseCode(500)
                            .setBody("""{"ok":false,"pesan":"Gagal memuat POS."}""")
                    }
                    return MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"ok":true,"tanggal":"2026-12-10","summary":{"jumlah_transaksi":2,"total_item":4,"omzet_tunai":60000,"omzet_qris":20000,"total_omzet":80000},"transactions":[]}""")
                }
                return MockResponse().setResponseCode(404)
            }
        }

        val vm = trackVm { RekapViewModel(adminRepository, posRepository, jakartaClock) }
        waitUntil { !vm.uiState.value.isLoading }

        assertEquals(25, vm.uiState.value.recap?.summary?.totalBox)
        assertEquals(80_000, vm.uiState.value.posTransactions?.summary?.totalOmzet)

        // Same date refresh error -> keep cached recap & posTransactions
        failSameDateRefresh = true
        vm.refresh()
        waitUntil { !vm.uiState.value.isLoading }
        assertNotNull(vm.uiState.value.recap)
        assertNotNull(vm.uiState.value.posTransactions)
        assertNotNull(vm.uiState.value.errorMessage)

        // Switching to a new date fails -> both recap and posTransactions must be cleared (null)
        failSameDateRefresh = false
        failDate = true
        vm.selectDate("2026-12-15")
        waitUntil { !vm.uiState.value.isLoading }
        assertEquals("2026-12-15", vm.uiState.value.tanggal)
        assertNull(vm.uiState.value.recap)
        assertNull(vm.uiState.value.posTransactions)
        assertNotNull(vm.uiState.value.errorMessage)
    }

    private fun waitUntil(timeoutMs: Long = 3_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!condition() && System.currentTimeMillis() < deadline) {
            runBlocking { delay(20) }
        }
        assertTrue("Condition was not satisfied within ${timeoutMs}ms", condition())
    }
}
