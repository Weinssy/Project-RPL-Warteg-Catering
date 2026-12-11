package com.wartegpaksanam.app.feature.pos

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.wartegpaksanam.app.core.datastore.UserPreferencesDataStore
import com.wartegpaksanam.app.core.network.DynamicBaseUrlInterceptor
import com.wartegpaksanam.app.core.network.WartegApiService
import com.wartegpaksanam.app.core.network.defaultWartegJson
import com.wartegpaksanam.app.data.model.CatalogMenuItemDto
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
class FastPosViewModelTest {

    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    // 2026-12-09T18:00:00Z = 2026-12-10 01:00 WIB (Asia/Jakarta date boundary check!)
    private val jakartaClock: Clock = Clock.fixed(
        Instant.parse("2026-12-09T18:00:00Z"),
        ZoneId.of("Asia/Jakarta")
    )

    private val mainDispatcher = UnconfinedTestDispatcher()
    private val viewModelStore = ViewModelStore()
    private lateinit var server: MockWebServer
    private lateinit var dataStoreScope: CoroutineScope
    private lateinit var preferences: UserPreferencesDataStore
    private lateinit var posRepository: PosRepository
    private lateinit var adminRepository: AdminRepository

    private val recordedPostBodies = mutableListOf<String>()
    private val recordedToggleBodies = mutableListOf<String>()
    private var toggleResultAvailable = false
    private var sayurSopAktif = true

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        recordedPostBodies.clear()
        recordedToggleBodies.clear()
        toggleResultAvailable = false
        sayurSopAktif = true

        server = MockWebServer().apply {
            dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.path.orEmpty()
                    return when {
                        path.startsWith("/api/admin/pos/catalog") -> MockResponse()
                            .setResponseCode(200)
                            .setBody(
                                """
                                {
                                  "ok": true,
                                  "tanggal": "2026-12-10",
                                  "menus": [
                                    {
                                      "id": 1,
                                      "nama": "Paket Ayam Goreng",
                                      "deskripsi": "Nasi + ayam goreng + sambal",
                                      "harga": 25000,
                                      "kategori": "paket a",
                                      "aktif": true,
                                      "tersedia_hari_ini": true,
                                      "stok_hari_ini": 0,
                                      "sisa_stok_hari_ini": 0,
                                      "unit": "box"
                                    },
                                    {
                                      "id": 2,
                                      "nama": "Rendang Sapi",
                                      "deskripsi": "Daging empuk bumbu padang",
                                      "harga": 15000,
                                      "kategori": "lauk",
                                      "aktif": true,
                                      "tersedia_hari_ini": false,
                                      "stok_hari_ini": 50,
                                      "sisa_stok_hari_ini": 50,
                                      "unit": "porsi"
                                    },
                                    {
                                      "id": 3,
                                      "nama": "Sayur Sop",
                                      "deskripsi": "Hangat dan segar",
                                      "harga": 6000,
                                      "kategori": "sayur",
                                      "aktif": $sayurSopAktif,
                                      "tersedia_hari_ini": true,
                                      "stok_hari_ini": 10,
                                      "sisa_stok_hari_ini": 10,
                                      "unit": "porsi"
                                    },
                                    {
                                      "id": 4,
                                      "nama": "Menu Dihapus",
                                      "deskripsi": "Sudah nonaktif",
                                      "harga": 12000,
                                      "kategori": "lauk",
                                      "aktif": false,
                                      "tersedia_hari_ini": true,
                                      "stok_hari_ini": 20,
                                      "sisa_stok_hari_ini": 20,
                                      "unit": "porsi"
                                    }
                                  ],
                                  "config": {
                                    "qris_gambar": "/uploads/qris.png",
                                    "qris_gambar_url": "/uploads/qris.png",
                                    "qris_nama_merchant": "Warteg Pak Sanam",
                                    "qris_nmid": "ID1020000123456",
                                    "qris_instruksi": "Scan QRIS di meja kasir"
                                  }
                                }
                                """.trimIndent()
                            )

                        path.startsWith("/api/admin/pos/transactions") && request.method == "GET" -> MockResponse()
                            .setResponseCode(200)
                            .setBody(
                                """
                                {
                                  "ok": true,
                                  "tanggal": "2026-12-10",
                                  "summary": {
                                    "jumlah_transaksi": 0,
                                    "total_item": 0,
                                    "omzet_tunai": 0,
                                    "omzet_qris": 0,
                                    "total_omzet": 0
                                  },
                                  "transactions": []
                                }
                                """.trimIndent()
                            )

                        path == "/api/admin/pos/transactions" && request.method == "POST" -> {
                            val body = request.body.readUtf8()
                            recordedPostBodies.add(body)
                            val isQris = body.contains("\"metode_bayar\":\"qris\"")
                            val uangDiterima = if (isQris) 56000 else 100000
                            val kembalian = if (isQris) 0 else 44000
                            val metode = if (isQris) "qris" else "tunai"
                            MockResponse()
                                .setResponseCode(201)
                                .setBody(
                                    """
                                    {
                                      "ok": true,
                                      "transaction": {
                                        "id": 901,
                                        "kode_struk": "POS-20261210-001",
                                        "tipe_pesanan": "dine_in",
                                        "metode_bayar": "$metode",
                                        "total_item": 3,
                                        "total_harga": 56000,
                                        "uang_diterima": $uangDiterima,
                                        "kembalian": $kembalian,
                                        "catatan": "",
                                        "dibuat_pada": "2026-12-10T10:15:00+07:00",
                                        "items": [
                                          {
                                            "id": 1,
                                            "transaksi_id": 901,
                                            "menu_id": 1,
                                            "nama_menu": "Paket Ayam Goreng",
                                            "unit": "box",
                                            "harga_satuan": 25000,
                                            "jumlah": 2,
                                            "subtotal": 50000
                                          },
                                          {
                                            "id": 2,
                                            "transaksi_id": 901,
                                            "menu_id": 3,
                                            "nama_menu": "Sayur Sop",
                                            "unit": "porsi",
                                            "harga_satuan": 6000,
                                            "jumlah": 1,
                                            "subtotal": 6000
                                          }
                                        ]
                                      }
                                    }
                                    """.trimIndent()
                                )
                        }

                        path == "/api/admin/menu/toggle" && request.method == "PATCH" -> {
                            val body = request.body.readUtf8()
                            recordedToggleBodies.add(body)
                            MockResponse()
                                .setResponseCode(200)
                                .setBody("""{"ok":true,"pesan":"Status menu diperbarui.","tersedia":$toggleResultAvailable}""")
                        }

                        else -> MockResponse().setResponseCode(404)
                    }
                }
            }
            start()
        }

        val json = defaultWartegJson()
        dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStoreFile = File(tempFolder.root, "pos_test_prefs.preferences_pb")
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

        posRepository = PosRepository(api = api, preferences = preferences, json = json)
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

    @Test
    fun `item tersediaHariIni false tetap tampil di katalog tapi diblokir saat ditambah ke keranjang`() {
        val vm = trackVm { FastPosViewModel(posRepository, adminRepository, jakartaClock) }
        waitUntil { !vm.uiState.value.isLoading }

        val menus = vm.uiState.value.menus
        assertEquals(3, menus.size)
        val habisMenu = menus.first { it.id == 2L }
        assertFalse(habisMenu.tersediaHariIni)

        vm.addOrIncrementMenu(habisMenu)
        assertTrue(vm.uiState.value.cartQuantities.isEmpty())
        assertEquals(0, vm.uiState.value.totalItem)
        assertEquals(0, vm.uiState.value.totalHarga)
        assertNotNull(vm.uiState.value.feedbackMessage)

        vm.setMenuQuantity(habisMenu, 3)
        assertTrue(vm.uiState.value.cartQuantities.isEmpty())
    }

    @Test
    fun `totalHarga keranjang kasir dihitung murni dari item terpilih dan mengabaikan sisaStokHariIni maupun diskon katering`() {
        val vm = trackVm { FastPosViewModel(posRepository, adminRepository, jakartaClock) }
        waitUntil { !vm.uiState.value.isLoading }

        // Paket Ayam Goreng punya sisaStokHariIni = 0, namun tersediaHariIni = true -> tetap bisa dijual di Fast POS.
        val ayam = vm.uiState.value.menus.first { it.id == 1L }
        val sop = vm.uiState.value.menus.first { it.id == 3L }

        vm.setMenuQuantity(ayam, 85) // melebihi ambang 80 box katering -> tidak boleh ada diskon 5%
        vm.addOrIncrementMenu(sop)

        assertEquals(86, vm.uiState.value.totalItem)
        assertEquals(85 * 25_000 + 6_000, vm.uiState.value.totalHarga)
    }

    @Test
    fun `pembayaran tunai menolak uang kurang dan menghitung kembalian saat valid`() {
        val vm = trackVm { FastPosViewModel(posRepository, adminRepository, jakartaClock) }
        waitUntil { !vm.uiState.value.isLoading }

        val ayam = vm.uiState.value.menus.first { it.id == 1L }
        val sop = vm.uiState.value.menus.first { it.id == 3L }

        vm.setMenuQuantity(ayam, 2) // 50.000
        vm.setMenuQuantity(sop, 1) // 6.000 -> total 56.000
        vm.openCheckoutSheet()
        assertTrue(vm.uiState.value.showCheckoutSheet)

        vm.selectPaymentMethod(PosPaymentMethod.TUNAI)
        vm.onCashInputChange("50000")
        assertFalse(vm.uiState.value.paymentCalc.valid)

        vm.submitTransaction()
        assertEquals(0, recordedPostBodies.size)
        assertNotNull(vm.uiState.value.checkoutErrorMessage)

        vm.setCashPreset(100_000)
        assertTrue(vm.uiState.value.paymentCalc.valid)
        assertEquals(44_000, vm.uiState.value.paymentCalc.kembalian)

        vm.submitTransaction()
        waitUntil { !vm.uiState.value.isSubmitting && vm.uiState.value.activeStrukTransaction != null }

        assertEquals(1, recordedPostBodies.size)
        assertTrue(recordedPostBodies.first().contains("\"uang_diterima\":100000"))
        assertTrue(vm.uiState.value.cartQuantities.isEmpty())
        assertFalse(vm.uiState.value.showCheckoutSheet)
        assertEquals("POS-20261210-001", vm.uiState.value.activeStrukTransaction?.kodeStruk)
        assertEquals(1, vm.uiState.value.todayTransactions.size)
        assertEquals(56_000, vm.uiState.value.todaySummary.omzetTunai)
    }

    @Test
    fun `pembayaran qris mengunci kembalian nol dan mengirim uang diterima sama dengan totalHarga`() {
        val vm = trackVm { FastPosViewModel(posRepository, adminRepository, jakartaClock) }
        waitUntil { !vm.uiState.value.isLoading }

        val ayam = vm.uiState.value.menus.first { it.id == 1L }
        val sop = vm.uiState.value.menus.first { it.id == 3L }
        vm.setMenuQuantity(ayam, 2)
        vm.setMenuQuantity(sop, 1) // 56.000

        vm.openCheckoutSheet()
        vm.onCashInputChange("100000") // sisa input tunai sebelum pindah ke QRIS
        vm.selectPaymentMethod(PosPaymentMethod.QRIS)

        assertTrue(vm.uiState.value.paymentCalc.valid)
        assertEquals(56_000, vm.uiState.value.paymentCalc.uangDiterima)
        assertEquals(0, vm.uiState.value.paymentCalc.kembalian)

        vm.submitTransaction()
        waitUntil { !vm.uiState.value.isSubmitting && vm.uiState.value.activeStrukTransaction != null }

        assertEquals(1, recordedPostBodies.size)
        assertTrue(recordedPostBodies.first().contains("\"metode_bayar\":\"qris\""))
        assertTrue(recordedPostBodies.first().contains("\"uang_diterima\":56000"))
        assertEquals(0, vm.uiState.value.activeStrukTransaction?.kembalian)
        assertEquals(56_000, vm.uiState.value.todaySummary.omzetQris)
    }

    @Test
    fun `sakelar Atur Habis memanggil toggleDailyMenu untuk tanggal Jakarta hari ini dan menghapus item habis dari keranjang`() {
        val vm = trackVm { FastPosViewModel(posRepository, adminRepository, jakartaClock) }
        waitUntil { !vm.uiState.value.isLoading }

        val ayam = vm.uiState.value.menus.first { it.id == 1L }
        vm.addOrIncrementMenu(ayam)
        assertEquals(1, vm.uiState.value.cartQuantities[1L])

        toggleResultAvailable = false
        vm.toggleMenuAvailability(ayam)
        waitUntil { vm.uiState.value.togglingMenuIds.isEmpty() && !vm.uiState.value.menus.first { it.id == 1L }.tersediaHariIni }

        assertEquals(1, recordedToggleBodies.size)
        assertTrue(recordedToggleBodies.first().contains("\"tanggal\":\"2026-12-10\""))
        assertTrue(recordedToggleBodies.first().contains("\"menu_id\":1"))
        assertTrue(recordedToggleBodies.first().contains("\"tersedia\":false"))
        assertNull(vm.uiState.value.cartQuantities[1L])
        assertEquals(0, vm.uiState.value.totalItem)
    }

    @Test
    fun `item aktif false disaring dari menus dan filteredMenus serta ditolak saat ditambah ke keranjang`() {
        val vm = trackVm { FastPosViewModel(posRepository, adminRepository, jakartaClock) }
        waitUntil { !vm.uiState.value.isLoading }

        // Id 4 ("Menu Dihapus", aktif=false) hadir di JSON katalog tetapi wajib disaring keluar.
        assertEquals(3, vm.uiState.value.menus.size)
        assertTrue(vm.uiState.value.menus.none { it.id == 4L })
        assertTrue(vm.uiState.value.filteredMenus.none { it.id == 4L })

        val inactiveMenu = CatalogMenuItemDto(
            id = 4L,
            nama = "Menu Dihapus",
            harga = 12_000,
            kategori = "lauk",
            aktif = false,
            tersediaHariIni = true,
            unit = "porsi"
        )

        vm.addOrIncrementMenu(inactiveMenu)
        assertTrue(vm.uiState.value.cartQuantities.isEmpty())
        assertEquals(0, vm.uiState.value.totalItem)
        assertNotNull(vm.uiState.value.feedbackMessage)

        vm.clearFeedback()
        vm.setMenuQuantity(inactiveMenu, 2)
        assertTrue(vm.uiState.value.cartQuantities.isEmpty())
        assertEquals(0, vm.uiState.value.totalItem)
        assertNotNull(vm.uiState.value.feedbackMessage)

        // Jika item aktif di keranjang kemudian dinonaktifkan di server lalu refresh(), wajib dipangkas.
        val sop = vm.uiState.value.menus.first { it.id == 3L }
        vm.addOrIncrementMenu(sop)
        assertEquals(1, vm.uiState.value.cartQuantities[3L])

        sayurSopAktif = false
        vm.refresh()
        waitUntil { !vm.uiState.value.isLoading }

        assertTrue(vm.uiState.value.menus.none { it.id == 3L })
        assertNull(vm.uiState.value.cartQuantities[3L])
        assertEquals(0, vm.uiState.value.totalItem)
    }

    private fun waitUntil(timeoutMs: Long = 3_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!condition() && System.currentTimeMillis() < deadline) {
            runBlocking { delay(20) }
        }
        assertTrue("Condition was not satisfied within ${timeoutMs}ms", condition())
    }
}
