package com.wartegpaksanam.app.feature.customer

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.wartegpaksanam.app.core.datastore.CartDraftState
import com.wartegpaksanam.app.core.datastore.UserPreferencesDataStore
import com.wartegpaksanam.app.core.network.DynamicBaseUrlInterceptor
import com.wartegpaksanam.app.core.network.WartegApiService
import com.wartegpaksanam.app.core.network.defaultWartegJson
import com.wartegpaksanam.app.data.model.CatalogMenuItemDto
import com.wartegpaksanam.app.data.repository.CustomerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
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
class CustomerStateTest {

    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    private val jakartaClock: Clock = Clock.fixed(
        Instant.parse("2026-12-09T03:00:00Z"), // 2026-12-09 10:00 WIB
        ZoneId.of("Asia/Jakarta")
    )

    private val mainDispatcher = UnconfinedTestDispatcher()
    private lateinit var server: MockWebServer
    private lateinit var dataStoreScope: CoroutineScope
    private lateinit var preferences: UserPreferencesDataStore
    private lateinit var repository: CustomerRepository
    private lateinit var json: Json

    private val paketA = CatalogMenuItemDto(
        id = 1L,
        nama = "Paket Ayam Goreng",
        harga = 25_000,
        kategori = "paket a",
        aktif = true,
        tersediaHariIni = true,
        sisaStokHariIni = 120,
        unit = "box"
    )

    private val nasiPutih = CatalogMenuItemDto(
        id = 2L,
        nama = "Nasi Putih Box",
        harga = 8_000,
        kategori = "nasi",
        aktif = true,
        tersediaHariIni = true,
        sisaStokHariIni = 100,
        unit = "box"
    )

    private val laukTambahan = CatalogMenuItemDto(
        id = 3L,
        nama = "Telur Balado",
        harga = 6_000,
        kategori = "lauk",
        aktif = true,
        tersediaHariIni = true,
        sisaStokHariIni = 40,
        unit = "porsi"
    )

    private val sayurTambahan = CatalogMenuItemDto(
        id = 4L,
        nama = "Tumis Kangkung",
        harga = 5_000,
        kategori = "sayur",
        aktif = true,
        tersediaHariIni = true,
        sisaStokHariIni = 30,
        unit = "porsi"
    )

    private val allMenus = listOf(paketA, nasiPutih, laukTambahan, sayurTambahan)

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        server = MockWebServer().apply { start() }
        json = defaultWartegJson()
        dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStoreFile = File(tempFolder.root, "customer_test_prefs.preferences_pb")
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
        repository = CustomerRepository(api = api, preferences = preferences, json = json)
    }

    @After
    fun tearDown() {
        runBlocking { dataStoreScope.coroutineContext[Job]?.cancelAndJoin() }
        server.shutdown()
        Dispatchers.resetMain()
    }

    @Test
    fun `box item dibatasi oleh sisa kuota harian dan stok item`() {
        val initial = mapOf(paketA.id to 80)
        val result = CustomerCartEngine.updateItemQuantity(
            quantities = initial,
            menu = nasiPutih,
            requestedQty = 50,
            menus = allMenus,
            sisaKuota = 110
        )

        assertEquals(30, result.appliedQty)
        assertEquals(30, result.updatedQuantities[nasiPutih.id])
        assertNotNull(result.noticeMessage)
    }

    @Test
    fun `lauk dan sayur porsi tidak memakan kuota box walau total box sudah mencapai 120`() {
        val initial = mapOf(paketA.id to 120)
        val result = CustomerCartEngine.updateItemQuantity(
            quantities = initial,
            menu = laukTambahan,
            requestedQty = 25,
            menus = allMenus,
            sisaKuota = 120
        )

        assertEquals(25, result.appliedQty)
        assertEquals(25, result.updatedQuantities[laukTambahan.id])
        assertNull(result.noticeMessage)

        val cappedByStock = CustomerCartEngine.updateItemQuantity(
            quantities = result.updatedQuantities,
            menu = sayurTambahan,
            requestedQty = 50,
            menus = allMenus,
            sisaKuota = 120
        )
        assertEquals(30, cappedByStock.appliedQty)
        assertNotNull(cappedByStock.noticeMessage)
    }

    @Test
    fun `diskon 5 persen hanya aktif jika totalBox minimal 80 dan tidak menghitung porsi`() {
        val lines79Box = CustomerCartEngine.buildCartLines(
            quantities = mapOf(paketA.id to 79, laukTambahan.id to 20),
            menus = allMenus
        )
        val pricing79 = CustomerCartEngine.calculatePricing(lines79Box)
        assertEquals(79, pricing79.totalBox)
        assertEquals(20, pricing79.totalPorsi)
        assertEquals(0, pricing79.diskon)
        assertFalse(pricing79.isDiscountEligible)
        assertEquals(1, pricing79.boxNeededForDiscount)

        val lines80Box = CustomerCartEngine.buildCartLines(
            quantities = mapOf(paketA.id to 80, laukTambahan.id to 10),
            menus = allMenus
        )
        val pricing80 = CustomerCartEngine.calculatePricing(lines80Box)
        assertEquals(80, pricing80.totalBox)
        assertEquals(10, pricing80.totalPorsi)
        assertEquals(2_060_000, pricing80.subtotal)
        assertEquals(103_000, pricing80.diskon)
        assertEquals(1_957_000, pricing80.nominalBayar)
        assertTrue(pricing80.isDiscountEligible)
    }

    @Test
    fun `sinkronisasi katalog menghapus menu habis dan menyesuaikan stok serta harga terbaru`() {
        val updatedPaketA = paketA.copy(harga = 27_000, sisaStokHariIni = 15)
        val soldOutLauk = laukTambahan.copy(tersediaHariIni = false, sisaStokHariIni = 0)
        val newCatalog = listOf(updatedPaketA, soldOutLauk)

        val sync = CustomerCartEngine.syncQuantitiesWithCatalog(
            quantities = mapOf(paketA.id to 25, laukTambahan.id to 10),
            menus = newCatalog
        )

        assertEquals(mapOf(paketA.id to 15), sync.updatedQuantities)
        assertTrue(sync.adjustedMessages.isNotEmpty())

        val lines = CustomerCartEngine.buildCartLines(sync.updatedQuantities, newCatalog)
        assertEquals(1, lines.size)
        assertEquals(27_000, lines.first().harga)
        assertEquals(15, lines.first().jumlah)
    }

    @Test
    fun `tanggal dan jam pickup invalid otomatis jatuh ke default H+1 dan 11_00 WIB`() {
        assertEquals(30, CustomerCartEngine.availablePickupDates(jakartaClock).size)
        assertEquals(
            "2026-12-10",
            CustomerCartEngine.resolveEffectivePickupDate("2026-12-09", jakartaClock)
        )
        assertEquals(
            "2026-12-15",
            CustomerCartEngine.resolveEffectivePickupDate("2026-12-15", jakartaClock)
        )
        assertEquals("11:00", CustomerCartEngine.resolveEffectivePickupTime("07:00"))
        assertEquals("14:30", CustomerCartEngine.resolveEffectivePickupTime("14:30"))
    }

    @Test
    fun `filter kategori paket mencocokkan semua varian paket a b c`() {
        assertTrue(CustomerCartEngine.menuMatchesCategory(paketA, "semua"))
        assertTrue(CustomerCartEngine.menuMatchesCategory(paketA, "paket"))
        assertFalse(CustomerCartEngine.menuMatchesCategory(nasiPutih, "paket"))
        assertTrue(CustomerCartEngine.menuMatchesCategory(nasiPutih, "nasi"))
        assertTrue(CustomerCartEngine.menuMatchesCategory(laukTambahan, "lauk"))
        assertTrue(CustomerCartEngine.menuMatchesCategory(sayurTambahan, "sayur"))
    }

    @Test
    fun `perubahan draft bersamaan pada CheckoutViewModel mempertahankan seluruh field tanpa saling menimpa`() = runBlocking {
        preferences.saveCartDraft(
            CartDraftState(
                quantities = mapOf(1L to 12),
                tanggalAmbil = "2026-12-10",
                jamAmbil = "11:00"
            )
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody(catalogJson("2026-12-10", terpakai = 10)))

        val store = ViewModelStore()
        val observedDraft = MutableStateFlow<CartDraftState?>(null)
        val collectorJob = launch {
            preferences.cartDraftFlow.collect { observedDraft.value = it }
        }
        try {
            val viewModel = ViewModelProvider(
                store,
                CustomerViewModelFactory(repository = repository, clock = jakartaClock)
            )[CheckoutViewModel::class.java]
            waitUntil { viewModel.uiState.value.hasLoadedCatalog }

            viewModel.onNamaChange("Budi Santoso")
            viewModel.onNoWaChange("081234567890")
            viewModel.onCatatanChange("Sambal dipisah")
            viewModel.onTimeSelected("14:30")

            waitUntil {
                val persisted = observedDraft.value
                persisted != null &&
                    persisted.namaPelanggan == "Budi Santoso" &&
                    persisted.noWa == "081234567890" &&
                    persisted.catatan == "Sambal dipisah" &&
                    persisted.jamAmbil == "14:30"
            }

            val finalPersisted = preferences.cartDraftFlow.first()
            assertEquals("Budi Santoso", finalPersisted.namaPelanggan)
            assertEquals("081234567890", finalPersisted.noWa)
            assertEquals("Sambal dipisah", finalPersisted.catatan)
            assertEquals("14:30", finalPersisted.jamAmbil)
            assertEquals(mapOf(1L to 12), finalPersisted.quantities)

            val state = viewModel.uiState.value
            assertEquals("Budi Santoso", state.namaPelanggan)
            assertEquals("081234567890", state.noWa)
            assertEquals("Sambal dipisah", state.catatan)
            assertEquals("14:30", state.jamAmbil)
            assertEquals(mapOf(1L to 12), state.quantities)
        } finally {
            collectorJob.cancel()
            store.clear()
        }
    }

    @Test
    fun `KatalogViewModel menghapus kuota lama saat gagal memuat tanggal baru`() = runBlocking {
        preferences.saveCartDraft(
            CartDraftState(
                quantities = mapOf(1L to 15),
                tanggalAmbil = "2026-12-10",
                jamAmbil = "11:00"
            )
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody(catalogJson("2026-12-10", terpakai = 20)))
        server.enqueue(MockResponse().setResponseCode(500).setBody("""{"ok":false,"pesan":"Gangguan server"}"""))

        val store = ViewModelStore()
        try {
            val katalogVm = ViewModelProvider(
                store,
                CustomerViewModelFactory(repository = repository, clock = jakartaClock)
            )[KatalogViewModel::class.java]
            waitUntil { katalogVm.uiState.value.quota?.tanggal == "2026-12-10" }
            assertEquals(100, katalogVm.uiState.value.sisaKuota)

            katalogVm.selectDate("2026-12-11")
            waitUntil { !katalogVm.uiState.value.isLoading && katalogVm.uiState.value.errorMessage != null }
            assertNull(katalogVm.uiState.value.quota)
            assertEquals(0, katalogVm.uiState.value.sisaKuota)
        } finally {
            store.clear()
        }
    }

    @Test
    fun `CheckoutViewModel mengosongkan kuota dan mencegah submit saat gagal memuat tanggal baru`() = runBlocking {
        preferences.saveCartDraft(
            CartDraftState(
                quantities = mapOf(1L to 15),
                tanggalAmbil = "2026-12-10",
                jamAmbil = "11:00",
                namaPelanggan = "Siti Aminah",
                noWa = "081298765432"
            )
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody(catalogJson("2026-12-10", terpakai = 20)))
        server.enqueue(MockResponse().setResponseCode(500).setBody("""{"ok":false,"pesan":"Server sibuk"}"""))

        val store = ViewModelStore()
        try {
            val checkoutVm = ViewModelProvider(
                store,
                CustomerViewModelFactory(repository = repository, clock = jakartaClock)
            )[CheckoutViewModel::class.java]
            waitUntil { checkoutVm.uiState.value.hasLoadedCatalog }
            assertEquals(100, checkoutVm.uiState.value.sisaKuota)

            val requestCountBeforeSwitch = server.requestCount
            checkoutVm.onDateSelected("2026-12-11")
            waitUntil { !checkoutVm.uiState.value.isLoadingCatalog && checkoutVm.uiState.value.submitError != null }

            assertNull(checkoutVm.uiState.value.quota)
            assertFalse(checkoutVm.uiState.value.hasLoadedCatalog)
            assertEquals(requestCountBeforeSwitch + 1, server.requestCount)

            var calledSuccess = false
            checkoutVm.submitOrder { _, _ -> calledSuccess = true }
            assertFalse(calledSuccess)
            assertEquals(requestCountBeforeSwitch + 1, server.requestCount)
            assertNotNull(checkoutVm.uiState.value.submitError)
        } finally {
            store.clear()
        }
    }

    private suspend fun waitUntil(timeoutMs: Long = 3_000L, condition: suspend () -> Boolean) {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < timeoutMs) {
            if (condition()) return
            delay(20L)
        }
        assertTrue("Condition timed out after ${timeoutMs}ms", condition())
    }

    private fun catalogJson(tanggal: String, terpakai: Int): String {
        val sisa = 120 - terpakai
        val persen = (terpakai * 100) / 120
        return """
            {
              "ok": true,
              "tanggal": "$tanggal",
              "quota": {
                "tanggal": "$tanggal",
                "kapasitas": 120,
                "terpakai": $terpakai,
                "sisa": $sisa,
                "persen": $persen
              },
              "menus": [
                {
                  "id": 1,
                  "nama": "Paket Ayam Goreng",
                  "deskripsi": "Ayam goreng + nasi + lalapan",
                  "harga": 25000,
                  "kategori": "paket a",
                  "aktif": true,
                  "foto_url": "",
                  "tersedia_hari_ini": true,
                  "stok_hari_ini": 120,
                  "terpesan_hari_ini": $terpakai,
                  "sisa_stok_hari_ini": 120,
                  "unit": "box"
                }
              ]
            }
        """.trimIndent()
    }
}
