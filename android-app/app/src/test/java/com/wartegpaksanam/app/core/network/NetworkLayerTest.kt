package com.wartegpaksanam.app.core.network

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.wartegpaksanam.app.core.datastore.CartDraftState
import com.wartegpaksanam.app.core.datastore.UserPreferencesDataStore
import com.wartegpaksanam.app.core.util.MediaHelper
import com.wartegpaksanam.app.data.model.AdminUserDto
import com.wartegpaksanam.app.data.model.CreateOrderRequestDto
import com.wartegpaksanam.app.data.model.CreatePosTransactionItemRequestDto
import com.wartegpaksanam.app.data.model.CreatePosTransactionRequestDto
import com.wartegpaksanam.app.data.model.OrderItemRequestDto
import com.wartegpaksanam.app.data.model.toCateringPrintData
import com.wartegpaksanam.app.data.model.toPosPrintData
import com.wartegpaksanam.app.data.model.toPosSharePayload
import com.wartegpaksanam.app.data.model.toWaOrderPayload
import com.wartegpaksanam.app.data.repository.AdminRepository
import com.wartegpaksanam.app.data.repository.CustomerRepository
import com.wartegpaksanam.app.data.repository.PosRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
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
import java.util.concurrent.CopyOnWriteArrayList

class NetworkLayerTest {

    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    private lateinit var serverA: MockWebServer
    private lateinit var serverB: MockWebServer
    private lateinit var dataStoreScope: CoroutineScope
    private lateinit var preferences: UserPreferencesDataStore
    private lateinit var unauthorizedFlow: MutableSharedFlow<Unit>
    private lateinit var apiService: WartegApiService
    private lateinit var customerRepository: CustomerRepository
    private lateinit var adminRepository: AdminRepository
    private lateinit var posRepository: PosRepository
    private lateinit var json: Json

    @OptIn(ExperimentalSerializationApi::class)
    @Before
    fun setUp() {
        serverA = MockWebServer().apply { start() }
        serverB = MockWebServer().apply { start() }

        json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            explicitNulls = false
        }

        dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStoreFile = File(tempFolder.root, "test_prefs.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { dataStoreFile }
        )

        preferences = UserPreferencesDataStore(
            dataStore = dataStore,
            json = json,
            defaultBaseUrl = serverA.url("/").toString().trimEnd('/'),
            scope = dataStoreScope
        )

        unauthorizedFlow = MutableSharedFlow(extraBufferCapacity = 16)

        val okHttpClient = OkHttpClient.Builder()
            .addInterceptor(DynamicBaseUrlInterceptor { preferences.currentBaseUrl() })
            .addInterceptor(
                AuthInterceptor(
                    tokenProvider = { preferences.currentAdminToken() },
                    onUnauthorized = {
                        preferences.clearAdminSession()
                        unauthorizedFlow.tryEmit(Unit)
                    }
                )
            )
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl("https://placeholder.warteg.local/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

        apiService = retrofit.create(WartegApiService::class.java)
        customerRepository = CustomerRepository(apiService, preferences, json)
        adminRepository = AdminRepository(apiService, preferences, json)
        posRepository = PosRepository(apiService, preferences, json)
    }

    @After
    fun tearDown() {
        serverA.shutdown()
        serverB.shutdown()
        dataStoreScope.cancel()
    }

    @Test
    fun `DynamicBaseUrlInterceptor mengganti host dan port runtime tanpa restart OkHttpClient`() = runTest {
        serverA.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"ok":true,"tanggal":"2026-12-10","quota":{"tanggal":"2026-12-10","kapasitas":120,"terpakai":10,"sisa":110,"persen":8},"menus":[]}""")
        )
        serverB.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"ok":true,"tanggal":"2026-12-11","quota":{"tanggal":"2026-12-11","kapasitas":120,"terpakai":20,"sisa":100,"persen":17},"menus":[]}""")
        )

        preferences.setBaseUrl(serverA.url("/").toString())
        val resA = customerRepository.getCatalog("2026-12-10")
        assertTrue(resA is ApiResult.Success)
        val reqA = serverA.takeRequest()
        assertEquals("/api/catalog?tanggal=2026-12-10", reqA.path)
        assertEquals(0, serverB.requestCount)

        // Ganti baseUrl tanpa rebuild Retrofit atau OkHttpClient
        preferences.setBaseUrl(serverB.url("/").toString().trimEnd('/'))
        val resB = customerRepository.getCatalog("2026-12-11")
        assertTrue(resB is ApiResult.Success)
        val reqB = serverB.takeRequest()
        assertEquals("/api/catalog?tanggal=2026-12-11", reqB.path)
        assertEquals(1, serverA.requestCount)
    }

    @Test
    fun `DynamicBaseUrlInterceptor mempertahankan segmen base path`() = runTest {
        serverA.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"ok":true,"config":{"qris_gambar":"qris.png","qris_gambar_url":"/uploads/qris/qris.png","qris_nama_merchant":"Warteg Pak Sanam","qris_nmid":"ID1024","qris_instruksi":"Scan QRIS ini.","batas_bayar_jam":24}}""")
        )

        preferences.setBaseUrl(serverA.url("/staging/warteg/").toString())
        val result = customerRepository.getStoreConfig()
        assertTrue(result is ApiResult.Success)

        val recorded = serverA.takeRequest()
        assertEquals("/staging/warteg/api/config", recorded.path)

        val config = (result as ApiResult.Success).data
        assertEquals(
            MediaHelper.resolveMediaUrl("/uploads/qris/qris.png", "qris", preferences.currentBaseUrl()),
            config.qrisGambarUrl
        )
    }

    @Test
    fun `AuthInterceptor menyisipkan Bearer hanya pada endpoint admin non-login`() = runTest {
        val sampleAdmin = AdminUserDto(
            id = 1,
            username = "owner",
            nama = "Pak Sanam",
            role = "owner"
        )
        preferences.saveAdminSession("tok_rahasia_123", sampleAdmin)

        serverA.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setBody("""{"ok":true,"id":7,"kode":"WRT-20261210-001","token_nota":"nota_abc","total_box":10,"total_harga":230000,"diskon":0,"nominal_bayar":230000}""")
        )
        serverA.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"ok":true,"tanggal":"2026-12-10","stats":{"kapasitas_harian":120,"box_dipesan":10,"sisa_kuota":110,"persen_kuota":8,"total_stok_aktif":500,"menu_aktif_count":6,"menunggu_verifikasi":1},"recent_orders":[]}""")
        )
        serverA.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"ok":true,"token":"tok_baru_999","admin":{"id":1,"username":"owner","nama":"Pak Sanam","role":"owner","email":"","no_hp":"","jabatan":"Owner","foto":"","foto_url":"/uploads/1.jpeg","terakhir_login":null,"dibuat_pada":null}}""")
        )

        // 1. Endpoint pelanggan tidak boleh menerima header Authorization
        val orderRes = customerRepository.createOrder(
            CreateOrderRequestDto(
                namaPelanggan = "Budi Santoso",
                noWa = "081234567890",
                tanggalAmbil = "2026-12-10",
                jamAmbil = "11:00",
                catatan = "",
                items = listOf(OrderItemRequestDto(menuId = 1, jumlah = 10))
            )
        )
        assertTrue(orderRes is ApiResult.Success)
        val orderReq = serverA.takeRequest()
        assertEquals("/api/orders", orderReq.path)
        assertNull(orderReq.getHeader("Authorization"))

        // 2. Endpoint admin wajib membawa Authorization: Bearer <token>
        val dashRes = adminRepository.getDashboard("2026-12-10")
        assertTrue(dashRes is ApiResult.Success)
        val dashReq = serverA.takeRequest()
        assertEquals("/api/admin/dashboard?tanggal=2026-12-10", dashReq.path)
        assertEquals("Bearer tok_rahasia_123", dashReq.getHeader("Authorization"))

        // 3. Endpoint login wajib membawa X-Client-Platform: android tanpa Bearer lama
        val loginRes = adminRepository.login("owner", "rahasia")
        assertTrue(loginRes is ApiResult.Success)
        val loginReq = serverA.takeRequest()
        assertEquals("/api/admin/auth/login", loginReq.path)
        assertEquals("android", loginReq.getHeader("X-Client-Platform"))
        assertNull(loginReq.getHeader("Authorization"))
        assertEquals("tok_baru_999", preferences.currentAdminToken())
    }

    @Test
    fun `HTTP 401 pada endpoint admin memicu clearAdminSession dan onUnauthorizedFlow`() = runTest {
        val events = CopyOnWriteArrayList<Unit>()
        val collectJob = launch {
            unauthorizedFlow.collect { events.add(it) }
        }

        preferences.saveAdminSession(
            token = "tok_expired",
            admin = AdminUserDto(id = 2, username = "kasir", nama = "Kasir", role = "admin")
        )
        assertNotNull(preferences.adminSessionFlow.first())

        serverA.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"ok":false,"pesan":"Sesi tidak valid."}""")
        )

        val result = adminRepository.getOrders()
        assertTrue(result is ApiResult.Error)
        val error = result as ApiResult.Error
        assertEquals(401, error.httpCode)
        assertTrue(error.isUnauthorized)
        assertEquals("Sesi tidak valid.", error.message)

        assertNull(preferences.adminSessionFlow.first())
        assertNull(preferences.currentAdminToken())
        assertEquals(1, events.size)

        collectJob.cancel()
    }

    @Test
    fun `HTTP 401 pada login tidak memicu onUnauthorizedFlow dan memparsing pesan error`() = runTest {
        val events = CopyOnWriteArrayList<Unit>()
        val collectJob = launch {
            unauthorizedFlow.collect { events.add(it) }
        }

        serverA.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"ok":false,"pesan":"Username atau kata sandi salah."}""")
        )

        val result = adminRepository.login("owner", "passwordsalah")
        assertTrue(result is ApiResult.Error)
        val error = result as ApiResult.Error
        assertEquals(401, error.httpCode)
        assertEquals("Username atau kata sandi salah.", error.message)
        assertEquals(0, events.size)

        collectJob.cancel()
    }

    @Test
    fun `PosTransactionDto mengizinkan admin_id null dan PosRepository memparsing transaksi`() = runTest {
        preferences.saveAdminSession(
            token = "tok_pos",
            admin = AdminUserDto(id = 1, username = "owner", nama = "Pak Sanam", role = "owner")
        )

        serverA.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setBody(
                    """
                    {
                      "ok": true,
                      "transaction": {
                        "id": 99,
                        "kode_struk": "POS-20261210-001",
                        "admin_id": null,
                        "tipe_pesanan": "dine_in",
                        "metode_bayar": "tunai",
                        "total_item": 2,
                        "total_harga": 46000,
                        "uang_diterima": 50000,
                        "kembalian": 4000,
                        "catatan": null,
                        "dibuat_pada": "2026-12-10T10:15:00+07:00",
                        "items": [
                          {
                            "id": 10,
                            "transaksi_id": 99,
                            "menu_id": 1,
                            "nama_menu": "Paket Ayam Goreng",
                            "unit": "box",
                            "harga_satuan": 23000,
                            "jumlah": 2,
                            "subtotal": 46000
                          }
                        ]
                      }
                    }
                    """.trimIndent()
                )
        )

        val result = posRepository.createPosTransaction(
            CreatePosTransactionRequestDto(
                tipePesanan = "dine_in",
                metodeBayar = "tunai",
                uangDiterima = 50000,
                catatan = "",
                items = listOf(CreatePosTransactionItemRequestDto(menuId = 1, jumlah = 2))
            )
        )

        assertTrue(result is ApiResult.Success)
        val tx = (result as ApiResult.Success).data
        assertNull(tx.adminId)
        assertEquals("POS-20261210-001", tx.kodeStruk)
        assertEquals(4000, tx.kembalian)
        assertEquals(1, tx.items.size)

        val posPrint = tx.toPosPrintData()
        assertEquals("POS-20261210-001", posPrint.kodeStruk)
        assertEquals("Paket Ayam Goreng", posPrint.items.single().namaMenu)

        val posShare = tx.toPosSharePayload()
        assertEquals(46000, posShare.totalHarga)
        assertEquals(2, posShare.items.single().jumlah)
    }

    @Test
    fun `UserPreferencesDataStore menyimpan cartDraft dan riwayat pesanan pelanggan`() = runTest {
        val draft = CartDraftState(
            quantities = mapOf(1L to 10, 4L to 5),
            tanggalAmbil = "2026-12-12",
            jamAmbil = "11:30",
            namaPelanggan = "Siti Aminah",
            noWa = "081299988877",
            catatan = "Pisah sambal"
        )
        preferences.saveCartDraft(draft)
        assertEquals(draft, preferences.cartDraftFlow.first())

        preferences.clearCart()
        assertEquals(CartDraftState(), preferences.cartDraftFlow.first())

        preferences.recordCustomerOrder("081299988877", "WRT-20261210-001", "tok_1")
        preferences.recordCustomerOrder("081299988877", "WRT-20261210-002", "tok_2")
        preferences.recordCustomerOrder("081299988877", "WRT-20261210-001", "tok_1_new")

        val history = preferences.savedOrdersFlow.first()
        assertEquals("081299988877", history.lastNoWa)
        assertEquals(2, history.orders.size)
        assertEquals("WRT-20261210-001", history.orders.first().kode)
        assertEquals("tok_1_new", history.orders.first().tokenNota)
    }

    @Test
    fun `uploadPaymentProof mengirim multipart file dan token serta menormalkan URL bukti`() = runTest {
        val sampleFile = tempFolder.newFile("bukti_tf.png").apply {
            writeBytes(byteArrayOf(1, 2, 3, 4))
        }

        serverA.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"ok":true,"bukti_bayar_url":"/uploads/bukti/WRT-001.png","pesan":"Bukti berhasil diunggah."}""")
        )

        val result = customerRepository.uploadPaymentProof(
            kode = "WRT-20261210-001",
            token = "tok_nota_xyz",
            file = sampleFile
        )

        assertTrue(result is ApiResult.Success)
        val req = serverA.takeRequest()
        assertEquals("/api/orders/WRT-20261210-001/proof", req.path)
        assertNull(req.getHeader("Authorization"))
        val contentType = req.getHeader("Content-Type").orEmpty()
        assertTrue(contentType.startsWith("multipart/form-data"))
        val rawBody = req.body.readUtf8()
        assertTrue(rawBody.contains("name=\"token\""))
        assertTrue(rawBody.contains("tok_nota_xyz"))
        assertTrue(rawBody.contains("filename=\"bukti_tf.png\""))
        assertTrue(rawBody.contains("image/png"))

        val data = (result as ApiResult.Success).data
        assertEquals(
            "${preferences.currentBaseUrl()}/uploads/bukti/WRT-001.png",
            data.buktiBayarUrl
        )
    }

    @Test
    fun `getRecap mengabaikan field tak dikenal dan mapper ke model core akurat`() = runTest {
        preferences.saveAdminSession(
            token = "tok_owner",
            admin = AdminUserDto(id = 1, username = "owner", nama = "Pak Sanam", role = "owner")
        )

        serverA.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "ok": true,
                      "unknown_top_level": "ignored",
                      "bulan": "2026-12",
                      "tanggal": "2026-12-10",
                      "kapasitas_harian": 120,
                      "calendar": {
                        "2026-12-10": { "total_box": 80, "jumlah_pesanan": 1 }
                      },
                      "summary": {
                        "total_box": 80,
                        "sisa_kuota": 40,
                        "jumlah_pesanan": 1,
                        "total_omzet": 1748000
                      },
                      "menu_recap": [
                        { "menu_id": 1, "nama_menu": "Paket Ayam", "unit": "box", "total_jumlah": 80, "total_nominal": 1840000 }
                      ],
                      "orders": [
                        {
                          "id": 12,
                          "kode": "WRT-20261210-001",
                          "nama_pelanggan": "Budi",
                          "no_wa": "081234567890",
                          "tanggal_ambil": "2026-12-10",
                          "jam_ambil": "11:00",
                          "catatan": null,
                          "total_box": 80,
                          "total_harga": 1840000,
                          "diskon": 92000,
                          "nominal_bayar": 1748000,
                          "status": "Dikonfirmasi",
                          "metode_bayar": "qris",
                          "status_bayar": "lunas",
                          "bukti_bayar": null,
                          "bukti_bayar_url": "/uploads/bukti/12.jpg",
                          "dibuat_pada": "2026-12-09T09:00:00+07:00",
                          "items": [
                            {
                              "id": 3,
                              "pesanan_id": 12,
                              "menu_id": 1,
                              "nama_menu": "Paket Ayam",
                              "unit": "box",
                              "jumlah": 80,
                              "harga_satuan": 23000,
                              "subtotal": 1840000
                            }
                          ]
                        }
                      ],
                      "pos_summary": {
                        "jumlah_transaksi": 3,
                        "total_item": 5,
                        "omzet_tunai": 50000,
                        "omzet_qris": 25000,
                        "total_omzet": 75000
                      }
                    }
                    """.trimIndent()
                )
        )

        val result = adminRepository.getRecap(bulan = "2026-12", tanggal = "2026-12-10")
        assertTrue(result is ApiResult.Success)
        val recap = (result as ApiResult.Success).data
        assertEquals(80, recap.summary.totalBox)
        assertEquals(75000, recap.posSummary.totalOmzet)
        val order = recap.orders.single()
        assertEquals("${preferences.currentBaseUrl()}/uploads/bukti/12.jpg", order.buktiBayarUrl)

        val waPayload = order.toWaOrderPayload()
        assertEquals("WRT-20261210-001", waPayload.kode)
        assertEquals(92000, waPayload.diskon)

        val printData = order.toCateringPrintData()
        assertEquals(1748000, printData.nominalBayar)
        assertEquals("Paket Ayam", printData.items.single().namaMenu)
    }

    @Test
    fun `logout membersihkan sesi lokal meski server mengembalikan HTTP 500`() = runTest {
        preferences.saveAdminSession(
            token = "tok_to_logout",
            admin = AdminUserDto(id = 1, username = "owner", nama = "Pak Sanam", role = "owner")
        )
        serverA.enqueue(MockResponse().setResponseCode(500).setBody("""{"ok":false,"pesan":"Error"}"""))

        val result = adminRepository.logout()
        assertTrue(result is ApiResult.Success)
        val req = serverA.takeRequest()
        assertEquals("/api/admin/auth/logout", req.path)
        assertEquals("Bearer tok_to_logout", req.getHeader("Authorization"))
        assertNull(preferences.adminSessionFlow.first())
        assertNull(preferences.currentAdminToken())
    }

    @Test
    fun `AuthInterceptor mendukung base path prefix dan memparsing pesan error HTTP 400`() = runTest {
        val events = CopyOnWriteArrayList<Unit>()
        val job = launch { unauthorizedFlow.collect { events.add(it) } }

        preferences.setBaseUrl(serverA.url("/warteg-api/").toString())
        preferences.saveAdminSession(
            token = "tok_prefix",
            admin = AdminUserDto(id = 1, username = "owner", nama = "Pak Sanam", role = "owner")
        )

        serverA.enqueue(
            MockResponse()
                .setResponseCode(400)
                .setBody("""{"ok":false,"pesan":"Kuota harian tersisa 5 box."}""")
        )
        serverA.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"ok":false,"pesan":"Sesi berakhir."}""")
        )

        val orderFail = customerRepository.createOrder(
            CreateOrderRequestDto(
                namaPelanggan = "Ani",
                noWa = "081234567890",
                tanggalAmbil = "2026-12-10",
                jamAmbil = "10:00",
                items = listOf(OrderItemRequestDto(menuId = 1, jumlah = 20))
            )
        )
        assertTrue(orderFail is ApiResult.Error)
        assertEquals("Kuota harian tersisa 5 box.", (orderFail as ApiResult.Error).message)
        assertEquals(400, orderFail.httpCode)
        val orderReq = serverA.takeRequest()
        assertEquals("/warteg-api/api/orders", orderReq.path)
        assertNull(orderReq.getHeader("Authorization"))

        val admin401 = adminRepository.getAdminMenu("2026-12-10")
        assertTrue(admin401 is ApiResult.Error)
        assertTrue((admin401 as ApiResult.Error).isUnauthorized)
        val adminReq = serverA.takeRequest()
        assertEquals("/warteg-api/api/admin/menu?tanggal=2026-12-10", adminReq.path)
        assertEquals("Bearer tok_prefix", adminReq.getHeader("Authorization"))
        assertEquals(1, events.size)
        assertNull(preferences.currentAdminToken())

        job.cancel()
    }
}
