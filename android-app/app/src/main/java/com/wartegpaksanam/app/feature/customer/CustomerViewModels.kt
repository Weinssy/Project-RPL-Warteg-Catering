package com.wartegpaksanam.app.feature.customer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.wartegpaksanam.app.core.datastore.CartDraftState
import com.wartegpaksanam.app.core.datastore.SavedCustomerHistory
import com.wartegpaksanam.app.core.network.ApiResult
import com.wartegpaksanam.app.core.util.BusinessRules
import com.wartegpaksanam.app.core.util.PricingLine
import com.wartegpaksanam.app.core.util.PricingSummary
import com.wartegpaksanam.app.core.util.WartegConstants
import com.wartegpaksanam.app.data.model.CatalogMenuItemDto
import com.wartegpaksanam.app.data.model.CreateOrderRequestDto
import com.wartegpaksanam.app.data.model.DailyQuotaDto
import com.wartegpaksanam.app.data.model.OrderItemRequestDto
import com.wartegpaksanam.app.data.model.OrderWithDetailsDto
import com.wartegpaksanam.app.data.model.StoreConfigDto
import com.wartegpaksanam.app.data.repository.CustomerRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.time.Clock
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

data class CustomerCartLine(
    val menuId: Long,
    val nama: String,
    val harga: Int,
    val kategori: String,
    val unit: String,
    val fotoUrl: String,
    val jumlah: Int,
    val sisaStokHariIni: Int,
    val tersediaHariIni: Boolean,
    val isBox: Boolean
) {
    val subtotal: Int
        get() = (jumlah.toLong() * harga.toLong()).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}

data class CatalogSyncResult(
    val updatedQuantities: Map<Long, Int>,
    val adjustedMessages: List<String>
)

data class QuantityUpdateResult(
    val updatedQuantities: Map<Long, Int>,
    val appliedQty: Int,
    val noticeMessage: String? = null
)

/**
 * Logika murni keranjang katering: sinkronisasi harga/stok, hitung box vs porsi, dan batas kuota 120 box.
 */
object CustomerCartEngine {

    const val DEFAULT_PICKUP_TIME = "11:00"

    val PICKUP_TIME_OPTIONS: List<String> = listOf(
        "09:00", "09:30", "10:00", "10:30", "11:00", "11:30",
        "12:00", "12:30", "13:00", "13:30", "14:00", "14:30",
        "15:00", "15:30", "16:00", "16:30", "17:00", "17:30",
        "18:00", "18:30", "19:00"
    )

    fun availablePickupDates(
        clock: Clock = Clock.system(WartegConstants.JAKARTA_ZONE)
    ): List<LocalDate> {
        val minDate = BusinessRules.minPickupDate(clock)
        val maxDate = BusinessRules.maxPickupDate(clock)
        val dates = mutableListOf<LocalDate>()
        var cursor = minDate
        while (!cursor.isAfter(maxDate)) {
            dates.add(cursor)
            cursor = cursor.plusDays(1)
        }
        return dates
    }

    fun resolveEffectivePickupDate(
        savedDate: String?,
        clock: Clock = Clock.system(WartegConstants.JAKARTA_ZONE)
    ): String {
        val clean = savedDate?.trim().orEmpty()
        if (clean.isNotEmpty() && BusinessRules.validatePickupDate(clean, clock).valid) {
            return clean
        }
        return BusinessRules.minPickupDate(clock).toString()
    }

    fun resolveEffectivePickupTime(savedTime: String?): String {
        val clean = savedTime?.trim()?.take(5).orEmpty()
        if (clean.isNotEmpty() && BusinessRules.validatePickupTime(clean).valid) {
            return clean
        }
        return DEFAULT_PICKUP_TIME
    }

    fun isBoxMenu(menu: CatalogMenuItemDto): Boolean {
        val resolvedUnit = menu.unit.trim().lowercase(Locale.ROOT)
        return if (resolvedUnit == "box" || resolvedUnit == "porsi") {
            resolvedUnit == "box"
        } else {
            BusinessRules.getMenuUnit(menu.kategori) == "box"
        }
    }

    fun menuMatchesCategory(menu: CatalogMenuItemDto, categoryKey: String): Boolean {
        val key = categoryKey.trim().lowercase(Locale.ROOT)
        if (key.isEmpty() || key == "semua") return true
        val kategori = menu.kategori.trim().lowercase(Locale.ROOT)
        return if (key == "paket") {
            kategori.startsWith("paket")
        } else {
            kategori == key
        }
    }

    fun buildCartLines(
        quantities: Map<Long, Int>,
        menus: List<CatalogMenuItemDto>
    ): List<CustomerCartLine> {
        if (quantities.isEmpty() || menus.isEmpty()) return emptyList()
        val menuMap = menus.associateBy { it.id }
        return quantities.entries.mapNotNull { (menuId, qty) ->
            if (qty <= 0) return@mapNotNull null
            val menu = menuMap[menuId] ?: return@mapNotNull null
            val isBox = isBoxMenu(menu)
            CustomerCartLine(
                menuId = menu.id,
                nama = menu.nama,
                harga = menu.harga,
                kategori = menu.kategori,
                unit = if (isBox) "box" else "porsi",
                fotoUrl = menu.fotoUrl,
                jumlah = qty,
                sisaStokHariIni = menu.sisaStokHariIni,
                tersediaHariIni = menu.aktif && menu.tersediaHariIni && menu.sisaStokHariIni > 0,
                isBox = isBox
            )
        }
    }

    fun calculatePricing(lines: List<CustomerCartLine>): PricingSummary {
        return BusinessRules.calculateOrderPricing(
            lines.map { line ->
                PricingLine(
                    harga = line.harga,
                    jumlah = line.jumlah,
                    kategori = line.kategori,
                    unit = line.unit
                )
            }
        )
    }

    fun syncQuantitiesWithCatalog(
        quantities: Map<Long, Int>,
        menus: List<CatalogMenuItemDto>
    ): CatalogSyncResult {
        if (quantities.isEmpty()) {
            return CatalogSyncResult(updatedQuantities = emptyMap(), adjustedMessages = emptyList())
        }
        val menuMap = menus.associateBy { it.id }
        val next = linkedMapOf<Long, Int>()
        val messages = mutableListOf<String>()

        for ((menuId, rawQty) in quantities) {
            if (rawQty <= 0) continue
            val menu = menuMap[menuId]
            if (menu == null) {
                messages.add("Sebagian menu tidak lagi tersedia dan dihapus dari keranjang.")
                continue
            }
            if (!menu.aktif || !menu.tersediaHariIni || menu.sisaStokHariIni <= 0) {
                messages.add("${menu.nama} sedang habis pada tanggal ini dan dihapus dari keranjang.")
                continue
            }
            val capped = minOf(rawQty, menu.sisaStokHariIni)
            if (capped < rawQty) {
                messages.add("Jumlah ${menu.nama} disesuaikan ke sisa stok ($capped ${if (isBoxMenu(menu)) "box" else "porsi"}). ")
            }
            next[menuId] = capped
        }

        return CatalogSyncResult(
            updatedQuantities = next,
            adjustedMessages = messages.map { it.trim() }.distinct()
        )
    }

    fun updateItemQuantity(
        quantities: Map<Long, Int>,
        menu: CatalogMenuItemDto,
        requestedQty: Int,
        menus: List<CatalogMenuItemDto>,
        sisaKuota: Int
    ): QuantityUpdateResult {
        val cleanRequested = maxOf(0, requestedQty)
        val next = quantities.toMutableMap()

        if (cleanRequested == 0) {
            next.remove(menu.id)
            return QuantityUpdateResult(updatedQuantities = next, appliedQty = 0)
        }

        if (!menu.aktif || !menu.tersediaHariIni || menu.sisaStokHariIni <= 0) {
            next.remove(menu.id)
            return QuantityUpdateResult(
                updatedQuantities = next,
                appliedQty = 0,
                noticeMessage = "${menu.nama} sedang habis pada tanggal yang dipilih."
            )
        }

        val itemStockCap = maxOf(0, menu.sisaStokHariIni)
        val isBox = isBoxMenu(menu)
        val unitLabel = if (isBox) "box" else "porsi"

        val maxAllowed: Int
        val capReason: String?

        if (isBox) {
            val menuMap = menus.associateBy { it.id }
            val otherBoxes = quantities.entries.sumOf { (id, qty) ->
                if (id == menu.id || qty <= 0) 0
                else {
                    val otherMenu = menuMap[id]
                    if (otherMenu != null && isBoxMenu(otherMenu)) qty else 0
                }
            }
            val quotaRoom = maxOf(0, sisaKuota - otherBoxes)
            maxAllowed = minOf(itemStockCap, quotaRoom)
            capReason = when {
                cleanRequested > maxAllowed && quotaRoom < itemStockCap ->
                    if (quotaRoom == 0) {
                        "Kuota harian (${WartegConstants.KAPASITAS_HARIAN} box) untuk tanggal ini sudah penuh. Tambahan lauk/sayur masih bisa dipesan."
                    } else {
                        "Maksimal ${menu.nama} yang bisa ditambah adalah $quotaRoom box sesuai sisa kuota harian ($sisaKuota box)."
                    }
                cleanRequested > maxAllowed ->
                    "Stok ${menu.nama} tersisa $itemStockCap $unitLabel."
                else -> null
            }
        } else {
            // Tambahan lauk & sayur (porsi) tidak memakan kuota 120 box.
            maxAllowed = itemStockCap
            capReason = if (cleanRequested > maxAllowed) {
                "Stok ${menu.nama} tersisa $itemStockCap $unitLabel."
            } else {
                null
            }
        }

        val finalQty = cleanRequested.coerceIn(0, maxAllowed)
        if (finalQty <= 0) {
            next.remove(menu.id)
        } else {
            next[menu.id] = finalQty
        }

        return QuantityUpdateResult(
            updatedQuantities = next,
            appliedQty = finalQty,
            noticeMessage = capReason
        )
    }
}

data class KatalogUiState(
    val tanggalAmbil: String = BusinessRules.minPickupDate().toString(),
    val availableDates: List<LocalDate> = CustomerCartEngine.availablePickupDates(),
    val quota: DailyQuotaDto? = null,
    val menus: List<CatalogMenuItemDto> = emptyList(),
    val selectedCategory: String = "semua",
    val searchQuery: String = "",
    val quantities: Map<Long, Int> = emptyMap(),
    val cartLines: List<CustomerCartLine> = emptyList(),
    val pricing: PricingSummary = BusinessRules.calculateOrderPricing(emptyList()),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
) {
    val filteredMenus: List<CatalogMenuItemDto>
        get() {
            val q = searchQuery.trim().lowercase(Locale.ROOT)
            return menus.filter { menu ->
                menu.aktif &&
                    CustomerCartEngine.menuMatchesCategory(menu, selectedCategory) &&
                    (q.isEmpty() ||
                        menu.nama.lowercase(Locale.ROOT).contains(q) ||
                        menu.deskripsi.orEmpty().lowercase(Locale.ROOT).contains(q))
            }
        }

    val sisaKuota: Int
        get() = quota?.sisa ?: 0
}

class KatalogViewModel(
    private val repository: CustomerRepository,
    private val clock: Clock = Clock.system(WartegConstants.JAKARTA_ZONE)
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        KatalogUiState(
            tanggalAmbil = BusinessRules.minPickupDate(clock).toString(),
            availableDates = CustomerCartEngine.availablePickupDates(clock)
        )
    )
    val uiState: StateFlow<KatalogUiState> = _uiState.asStateFlow()

    private val draftMutex = Mutex()
    private val pendingDraftWrites = AtomicInteger(0)
    private var currentDraft = CartDraftState(
        tanggalAmbil = BusinessRules.minPickupDate(clock).toString(),
        jamAmbil = CustomerCartEngine.DEFAULT_PICKUP_TIME
    )
    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            val initialDraft = repository.cartDraftFlow.first()
            val effectiveDate = CustomerCartEngine.resolveEffectivePickupDate(initialDraft.tanggalAmbil, clock)
            val effectiveTime = CustomerCartEngine.resolveEffectivePickupTime(initialDraft.jamAmbil)
            val hydrated = draftMutex.withLock {
                currentDraft = initialDraft.copy(tanggalAmbil = effectiveDate, jamAmbil = effectiveTime)
                currentDraft
            }

            _uiState.update { state ->
                val lines = CustomerCartEngine.buildCartLines(hydrated.quantities, state.menus)
                state.copy(
                    tanggalAmbil = effectiveDate,
                    quantities = hydrated.quantities,
                    cartLines = lines,
                    pricing = CustomerCartEngine.calculatePricing(lines)
                )
            }

            loadCatalog(effectiveDate)

            repository.cartDraftFlow.collect { draft ->
                if (pendingDraftWrites.get() > 0) return@collect
                val date = CustomerCartEngine.resolveEffectivePickupDate(draft.tanggalAmbil, clock)
                val time = CustomerCartEngine.resolveEffectivePickupTime(draft.jamAmbil)
                val syncedDraft = draftMutex.withLock {
                    if (pendingDraftWrites.get() > 0) return@collect
                    currentDraft = draft.copy(tanggalAmbil = date, jamAmbil = time)
                    currentDraft
                }
                val dateChanged = _uiState.value.tanggalAmbil != date
                _uiState.update { state ->
                    val lines = CustomerCartEngine.buildCartLines(syncedDraft.quantities, state.menus)
                    state.copy(
                        tanggalAmbil = date,
                        quantities = syncedDraft.quantities,
                        cartLines = lines,
                        pricing = CustomerCartEngine.calculatePricing(lines),
                        quota = if (dateChanged) null else state.quota
                    )
                }
                if (dateChanged) {
                    loadCatalog(date)
                }
            }
        }
    }

    fun loadCatalog(tanggal: String? = null) {
        val targetDate = CustomerCartEngine.resolveEffectivePickupDate(
            tanggal ?: _uiState.value.tanggalAmbil,
            clock
        )
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { state ->
                val keepQuota = state.quota?.takeIf { it.tanggal == targetDate }
                state.copy(
                    isLoading = true,
                    errorMessage = null,
                    tanggalAmbil = targetDate,
                    quota = keepQuota
                )
            }
            when (val result = repository.getCatalog(targetDate)) {
                is ApiResult.Success -> {
                    val data = result.data
                    val baseQuantities = draftMutex.withLock { currentDraft.quantities }
                    val sync = CustomerCartEngine.syncQuantitiesWithCatalog(
                        quantities = baseQuantities,
                        menus = data.menus
                    )
                    if (sync.updatedQuantities != baseQuantities) {
                        persistDraft { it.copy(quantities = sync.updatedQuantities) }
                    }
                    val lines = CustomerCartEngine.buildCartLines(sync.updatedQuantities, data.menus)
                    val syncNotice = sync.adjustedMessages.firstOrNull()
                    _uiState.update { state ->
                        state.copy(
                            tanggalAmbil = data.tanggal.ifBlank { targetDate },
                            quota = data.quota,
                            menus = data.menus,
                            quantities = sync.updatedQuantities,
                            cartLines = lines,
                            pricing = CustomerCartEngine.calculatePricing(lines),
                            isLoading = false,
                            errorMessage = null,
                            feedbackMessage = syncNotice ?: state.feedbackMessage
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            quota = null,
                            isLoading = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun selectDate(isoDate: String) {
        val validation = BusinessRules.validatePickupDate(isoDate, clock)
        if (!validation.valid) {
            _uiState.update { it.copy(feedbackMessage = validation.message) }
            return
        }
        if (isoDate == _uiState.value.tanggalAmbil && _uiState.value.quota != null) return
        _uiState.update { it.copy(tanggalAmbil = isoDate, quota = null, errorMessage = null) }
        launchPersistDraft { it.copy(tanggalAmbil = isoDate) }
        loadCatalog(isoDate)
    }

    fun selectCategory(categoryKey: String) {
        _uiState.update { it.copy(selectedCategory = categoryKey) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun incrementMenu(menu: CatalogMenuItemDto) {
        val currentQty = _uiState.value.quantities[menu.id] ?: 0
        setMenuQuantity(menu, currentQty + 1)
    }

    fun decrementMenu(menu: CatalogMenuItemDto) {
        val currentQty = _uiState.value.quantities[menu.id] ?: 0
        setMenuQuantity(menu, maxOf(0, currentQty - 1))
    }

    fun setMenuQuantity(menu: CatalogMenuItemDto, requestedQty: Int) {
        val state = _uiState.value
        val result = CustomerCartEngine.updateItemQuantity(
            quantities = state.quantities,
            menu = menu,
            requestedQty = requestedQty,
            menus = state.menus,
            sisaKuota = state.sisaKuota
        )
        val nextLines = CustomerCartEngine.buildCartLines(result.updatedQuantities, state.menus)
        _uiState.update {
            it.copy(
                quantities = result.updatedQuantities,
                cartLines = nextLines,
                pricing = CustomerCartEngine.calculatePricing(nextLines),
                feedbackMessage = result.noticeMessage ?: it.feedbackMessage
            )
        }
        launchPersistDraft { it.copy(quantities = result.updatedQuantities) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    private fun launchPersistDraft(transform: (CartDraftState) -> CartDraftState) {
        pendingDraftWrites.incrementAndGet()
        viewModelScope.launch {
            try {
                persistDraft(transform)
            } finally {
                pendingDraftWrites.decrementAndGet()
            }
        }
    }

    private suspend fun persistDraft(transform: (CartDraftState) -> CartDraftState): CartDraftState {
        return draftMutex.withLock {
            val next = transform(currentDraft)
            currentDraft = next
            repository.saveCartDraft(next)
            next
        }
    }
}

data class CheckoutUiState(
    val tanggalAmbil: String = BusinessRules.minPickupDate().toString(),
    val jamAmbil: String = CustomerCartEngine.DEFAULT_PICKUP_TIME,
    val availableDates: List<LocalDate> = CustomerCartEngine.availablePickupDates(),
    val namaPelanggan: String = "",
    val noWa: String = "",
    val catatan: String = "",
    val quota: DailyQuotaDto? = null,
    val menus: List<CatalogMenuItemDto> = emptyList(),
    val quantities: Map<Long, Int> = emptyMap(),
    val cartLines: List<CustomerCartLine> = emptyList(),
    val pricing: PricingSummary = BusinessRules.calculateOrderPricing(emptyList()),
    val hasLoadedCatalog: Boolean = false,
    val isLoadingCatalog: Boolean = true,
    val isSubmitting: Boolean = false,
    val namaError: String? = null,
    val waError: String? = null,
    val dateError: String? = null,
    val timeError: String? = null,
    val quotaError: String? = null,
    val submitError: String? = null,
    val feedbackMessage: String? = null
) {
    val sisaKuota: Int
        get() = quota?.sisa ?: 0
}

class CheckoutViewModel(
    private val repository: CustomerRepository,
    private val clock: Clock = Clock.system(WartegConstants.JAKARTA_ZONE)
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CheckoutUiState(
            tanggalAmbil = BusinessRules.minPickupDate(clock).toString(),
            availableDates = CustomerCartEngine.availablePickupDates(clock)
        )
    )
    val uiState: StateFlow<CheckoutUiState> = _uiState.asStateFlow()

    private val draftMutex = Mutex()
    private val pendingDraftWrites = AtomicInteger(0)
    private var currentDraft = CartDraftState(
        tanggalAmbil = BusinessRules.minPickupDate(clock).toString(),
        jamAmbil = CustomerCartEngine.DEFAULT_PICKUP_TIME
    )
    private var initialFieldsHydrated = false
    private var catalogJob: Job? = null

    init {
        viewModelScope.launch {
            val initialDraft = repository.cartDraftFlow.first()
            val effectiveDate = CustomerCartEngine.resolveEffectivePickupDate(initialDraft.tanggalAmbil, clock)
            val effectiveTime = CustomerCartEngine.resolveEffectivePickupTime(initialDraft.jamAmbil)
            val hydrated = draftMutex.withLock {
                currentDraft = initialDraft.copy(tanggalAmbil = effectiveDate, jamAmbil = effectiveTime)
                initialFieldsHydrated = true
                currentDraft
            }

            _uiState.update { state ->
                val lines = CustomerCartEngine.buildCartLines(hydrated.quantities, state.menus)
                state.copy(
                    tanggalAmbil = effectiveDate,
                    jamAmbil = effectiveTime,
                    namaPelanggan = hydrated.namaPelanggan,
                    noWa = hydrated.noWa,
                    catatan = hydrated.catatan,
                    quantities = hydrated.quantities,
                    cartLines = lines,
                    pricing = CustomerCartEngine.calculatePricing(lines)
                )
            }

            refreshCatalogForDate(effectiveDate)

            repository.cartDraftFlow.collect { draft ->
                if (pendingDraftWrites.get() > 0) return@collect
                val wasExplicitlyCleared = draft == CartDraftState()
                val date = CustomerCartEngine.resolveEffectivePickupDate(draft.tanggalAmbil, clock)
                val time = CustomerCartEngine.resolveEffectivePickupTime(draft.jamAmbil)
                val syncedDraft = draftMutex.withLock {
                    if (pendingDraftWrites.get() > 0) return@collect
                    // Jangan menimpa isian teks aktif (nama/WA/catatan) dari echo DataStore setelah hidrasi awal.
                    currentDraft = if (wasExplicitlyCleared || !initialFieldsHydrated) {
                        draft.copy(tanggalAmbil = date, jamAmbil = time)
                    } else {
                        currentDraft.copy(
                            quantities = draft.quantities,
                            tanggalAmbil = date,
                            jamAmbil = time
                        )
                    }
                    initialFieldsHydrated = true
                    currentDraft
                }
                val dateChanged = _uiState.value.tanggalAmbil != date
                _uiState.update { state ->
                    val lines = CustomerCartEngine.buildCartLines(syncedDraft.quantities, state.menus)
                    state.copy(
                        tanggalAmbil = date,
                        jamAmbil = time,
                        namaPelanggan = if (wasExplicitlyCleared) "" else state.namaPelanggan,
                        noWa = if (wasExplicitlyCleared) "" else state.noWa,
                        catatan = if (wasExplicitlyCleared) "" else state.catatan,
                        quantities = syncedDraft.quantities,
                        cartLines = lines,
                        pricing = CustomerCartEngine.calculatePricing(lines),
                        quota = if (dateChanged) null else state.quota,
                        hasLoadedCatalog = if (dateChanged) false else state.hasLoadedCatalog
                    )
                }
                if (dateChanged) {
                    refreshCatalogForDate(date)
                }
            }
        }
    }

    fun refreshCatalogForDate(tanggal: String? = null) {
        val targetDate = CustomerCartEngine.resolveEffectivePickupDate(
            tanggal ?: _uiState.value.tanggalAmbil,
            clock
        )
        catalogJob?.cancel()
        catalogJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    tanggalAmbil = targetDate,
                    quota = null,
                    hasLoadedCatalog = false,
                    isLoadingCatalog = true,
                    quotaError = null,
                    submitError = null
                )
            }
            when (val result = repository.getCatalog(targetDate)) {
                is ApiResult.Success -> {
                    val data = result.data
                    val baseQuantities = draftMutex.withLock { currentDraft.quantities }
                    val sync = CustomerCartEngine.syncQuantitiesWithCatalog(
                        quantities = baseQuantities,
                        menus = data.menus
                    )
                    if (sync.updatedQuantities != baseQuantities) {
                        persistDraft { it.copy(quantities = sync.updatedQuantities) }
                    }
                    val lines = CustomerCartEngine.buildCartLines(sync.updatedQuantities, data.menus)
                    val pricing = CustomerCartEngine.calculatePricing(lines)
                    val quotaCheck = if (lines.isNotEmpty()) {
                        BusinessRules.validateOrderQuantityAndQuota(pricing.totalBox, data.quota.terpakai)
                    } else null

                    _uiState.update { state ->
                        state.copy(
                            tanggalAmbil = data.tanggal.ifBlank { targetDate },
                            quota = data.quota,
                            menus = data.menus,
                            quantities = sync.updatedQuantities,
                            cartLines = lines,
                            pricing = pricing,
                            hasLoadedCatalog = true,
                            isLoadingCatalog = false,
                            quotaError = quotaCheck?.takeIf { !it.valid }?.message,
                            feedbackMessage = sync.adjustedMessages.firstOrNull() ?: state.feedbackMessage
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            quota = null,
                            hasLoadedCatalog = false,
                            isLoadingCatalog = false,
                            submitError = result.message
                        )
                    }
                }
            }
        }
    }

    fun onNamaChange(value: String) {
        _uiState.update { it.copy(namaPelanggan = value, namaError = null, submitError = null) }
        launchPersistDraft { it.copy(namaPelanggan = value) }
    }

    fun onNoWaChange(value: String) {
        _uiState.update { it.copy(noWa = value, waError = null, submitError = null) }
        launchPersistDraft { it.copy(noWa = value) }
    }

    fun onCatatanChange(value: String) {
        _uiState.update { it.copy(catatan = value, submitError = null) }
        launchPersistDraft { it.copy(catatan = value) }
    }

    fun onDateSelected(isoDate: String) {
        val check = BusinessRules.validatePickupDate(isoDate, clock)
        if (!check.valid) {
            _uiState.update { it.copy(dateError = check.message) }
            return
        }
        _uiState.update {
            it.copy(
                tanggalAmbil = isoDate,
                quota = null,
                hasLoadedCatalog = false,
                dateError = null,
                quotaError = null,
                submitError = null
            )
        }
        launchPersistDraft { it.copy(tanggalAmbil = isoDate) }
        refreshCatalogForDate(isoDate)
    }

    fun onTimeSelected(jam: String) {
        val check = BusinessRules.validatePickupTime(jam)
        if (!check.valid) {
            _uiState.update { it.copy(timeError = check.message) }
            return
        }
        val cleanTime = jam.take(5)
        _uiState.update { it.copy(jamAmbil = cleanTime, timeError = null, submitError = null) }
        launchPersistDraft { it.copy(jamAmbil = cleanTime) }
    }

    fun incrementItem(menuId: Long) {
        val menu = _uiState.value.menus.firstOrNull { it.id == menuId } ?: return
        val qty = _uiState.value.quantities[menuId] ?: 0
        setItemQuantity(menu, qty + 1)
    }

    fun decrementItem(menuId: Long) {
        val menu = _uiState.value.menus.firstOrNull { it.id == menuId } ?: return
        val qty = _uiState.value.quantities[menuId] ?: 0
        setItemQuantity(menu, maxOf(0, qty - 1))
    }

    fun removeItem(menuId: Long) {
        val menu = _uiState.value.menus.firstOrNull { it.id == menuId } ?: return
        setItemQuantity(menu, 0)
    }

    fun setItemQuantity(menu: CatalogMenuItemDto, requestedQty: Int) {
        val state = _uiState.value
        val result = CustomerCartEngine.updateItemQuantity(
            quantities = state.quantities,
            menu = menu,
            requestedQty = requestedQty,
            menus = state.menus,
            sisaKuota = state.sisaKuota
        )
        val nextLines = CustomerCartEngine.buildCartLines(result.updatedQuantities, state.menus)
        val nextPricing = CustomerCartEngine.calculatePricing(nextLines)
        val quotaCheck = state.quota?.let {
            BusinessRules.validateOrderQuantityAndQuota(nextPricing.totalBox, it.terpakai)
        }
        _uiState.update {
            it.copy(
                quantities = result.updatedQuantities,
                cartLines = nextLines,
                pricing = nextPricing,
                quotaError = if (nextLines.isEmpty()) null else quotaCheck?.takeIf { q -> !q.valid }?.message,
                feedbackMessage = result.noticeMessage ?: it.feedbackMessage
            )
        }
        launchPersistDraft { it.copy(quantities = result.updatedQuantities) }
    }

    fun submitOrder(onSuccess: (kode: String, token: String) -> Unit) {
        val state = _uiState.value
        if (state.isSubmitting) return

        val activeQuota = state.quota
        if (!state.hasLoadedCatalog || activeQuota == null) {
            _uiState.update {
                it.copy(submitError = "Kuota tanggal pengambilan belum termuat. Silakan muat ulang terlebih dahulu.")
            }
            return
        }

        if (state.cartLines.isEmpty()) {
            _uiState.update { it.copy(submitError = "Keranjang masih kosong. Pilih menu terlebih dahulu.") }
            return
        }

        val nameCheck = BusinessRules.validateCustomerName(state.namaPelanggan)
        val waCheck = BusinessRules.validateWhatsApp(state.noWa)
        val dateCheck = BusinessRules.validatePickupDate(state.tanggalAmbil, clock)
        val timeCheck = BusinessRules.validatePickupTime(state.jamAmbil)
        val quotaCheck = BusinessRules.validateOrderQuantityAndQuota(
            requestedBox = state.pricing.totalBox,
            kuotaTerpakai = activeQuota.terpakai
        )

        if (!nameCheck.valid || !waCheck.valid || !dateCheck.valid || !timeCheck.valid || !quotaCheck.valid) {
            _uiState.update {
                it.copy(
                    namaError = nameCheck.takeIf { r -> !r.valid }?.message,
                    waError = waCheck.takeIf { r -> !r.valid }?.message,
                    dateError = dateCheck.takeIf { r -> !r.valid }?.message,
                    timeError = timeCheck.takeIf { r -> !r.valid }?.message,
                    quotaError = quotaCheck.takeIf { r -> !r.valid }?.message,
                    submitError = listOfNotNull(
                        nameCheck.takeIf { r -> !r.valid }?.message,
                        waCheck.takeIf { r -> !r.valid }?.message,
                        dateCheck.takeIf { r -> !r.valid }?.message,
                        timeCheck.takeIf { r -> !r.valid }?.message,
                        quotaCheck.takeIf { r -> !r.valid }?.message
                    ).firstOrNull()
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmitting = true,
                    namaError = null,
                    waError = null,
                    dateError = null,
                    timeError = null,
                    quotaError = null,
                    submitError = null
                )
            }
            val request = CreateOrderRequestDto(
                namaPelanggan = state.namaPelanggan.trim(),
                noWa = state.noWa.trim(),
                tanggalAmbil = state.tanggalAmbil,
                jamAmbil = state.jamAmbil.take(5),
                catatan = state.catatan.trim(),
                items = state.cartLines.map { line ->
                    OrderItemRequestDto(menuId = line.menuId, jumlah = line.jumlah)
                }
            )
            when (val result = repository.createOrder(request)) {
                is ApiResult.Success -> {
                    val data = result.data
                    val kode = data.kode.orEmpty()
                    val token = data.tokenNota.orEmpty()
                    _uiState.update { it.copy(isSubmitting = false) }
                    if (kode.isNotBlank() && token.isNotBlank()) {
                        onSuccess(kode, token)
                    } else {
                        _uiState.update {
                            it.copy(submitError = "Kode pesanan tidak diterima dari server.")
                        }
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            submitError = result.message
                        )
                    }
                }
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    private fun launchPersistDraft(transform: (CartDraftState) -> CartDraftState) {
        pendingDraftWrites.incrementAndGet()
        viewModelScope.launch {
            try {
                persistDraft(transform)
            } finally {
                pendingDraftWrites.decrementAndGet()
            }
        }
    }

    private suspend fun persistDraft(transform: (CartDraftState) -> CartDraftState): CartDraftState {
        return draftMutex.withLock {
            val next = transform(currentDraft)
            currentDraft = next
            repository.saveCartDraft(next)
            next
        }
    }
}

data class PembayaranUiState(
    val kode: String,
    val token: String,
    val order: OrderWithDetailsDto? = null,
    val config: StoreConfigDto? = null,
    val isLoading: Boolean = true,
    val isUploading: Boolean = false,
    val isSavingQris: Boolean = false,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
)

class PembayaranViewModel(
    private val repository: CustomerRepository,
    private val kode: String,
    private val token: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(PembayaranUiState(kode = kode, token = token))
    val uiState: StateFlow<PembayaranUiState> = _uiState.asStateFlow()

    init {
        loadOrderDetail()
    }

    fun loadOrderDetail() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = repository.getOrderDetail(kode = kode, token = token)) {
                is ApiResult.Success -> {
                    val order = result.data.order
                    if (order != null) {
                        repository.recordCustomerOrder(
                            noWa = order.noWa,
                            kode = order.kode,
                            tokenNota = order.tokenNota ?: token
                        )
                    }
                    _uiState.update {
                        it.copy(
                            order = order,
                            config = result.data.config,
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun uploadPaymentProof(file: File) {
        if (_uiState.value.isUploading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isUploading = true, feedbackMessage = null) }
            when (val result = repository.uploadPaymentProof(kode = kode, token = token, file = file)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isUploading = false,
                            feedbackMessage = "Bukti pembayaran berhasil diunggah. Menunggu verifikasi admin."
                        )
                    }
                    loadOrderDetail()
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isUploading = false,
                            feedbackMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun setSavingQris(saving: Boolean) {
        _uiState.update { it.copy(isSavingQris = saving) }
    }

    fun showFeedback(message: String) {
        _uiState.update { it.copy(feedbackMessage = message) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}

data class InvoiceUiState(
    val kode: String,
    val token: String,
    val order: OrderWithDetailsDto? = null,
    val config: StoreConfigDto? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

class InvoiceViewModel(
    private val repository: CustomerRepository,
    private val kode: String,
    private val token: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(InvoiceUiState(kode = kode, token = token))
    val uiState: StateFlow<InvoiceUiState> = _uiState.asStateFlow()

    init {
        loadInvoice()
    }

    fun loadInvoice() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = repository.getOrderDetail(kode = kode, token = token)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            order = result.data.order,
                            config = result.data.config,
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }
}

data class CekStatusUiState(
    val noWaInput: String = "",
    val kodeInput: String = "",
    val savedHistory: SavedCustomerHistory = SavedCustomerHistory(),
    val orders: List<OrderWithDetailsDto> = emptyList(),
    val hasSearched: Boolean = false,
    val isLoading: Boolean = false,
    val validationError: String? = null,
    val errorMessage: String? = null
)

class CekStatusViewModel(
    private val repository: CustomerRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CekStatusUiState())
    val uiState: StateFlow<CekStatusUiState> = _uiState.asStateFlow()

    private var didAutoLookup = false

    init {
        viewModelScope.launch {
            repository.savedOrdersFlow.collect { history ->
                _uiState.update { state ->
                    val nextWa = if (state.noWaInput.isBlank() && history.lastNoWa.isNotBlank()) {
                        history.lastNoWa
                    } else {
                        state.noWaInput
                    }
                    state.copy(savedHistory = history, noWaInput = nextWa)
                }
                if (!didAutoLookup && history.lastNoWa.isNotBlank()) {
                    didAutoLookup = true
                    performLookup(history.lastNoWa, "")
                }
            }
        }
    }

    fun onNoWaChange(value: String) {
        _uiState.update { it.copy(noWaInput = value, validationError = null, errorMessage = null) }
    }

    fun onKodeChange(value: String) {
        _uiState.update { it.copy(kodeInput = value.uppercase(Locale.ROOT), errorMessage = null) }
    }

    fun searchOrders() {
        val wa = _uiState.value.noWaInput.trim()
        val kode = _uiState.value.kodeInput.trim()
        val waCheck = BusinessRules.validateWhatsApp(wa)
        if (!waCheck.valid) {
            _uiState.update { it.copy(validationError = waCheck.message) }
            return
        }
        performLookup(wa, kode)
    }

    private fun performLookup(noWa: String, kode: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    validationError = null,
                    errorMessage = null
                )
            }
            when (val result = repository.lookupOrders(noWa = noWa, kode = kode)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            orders = result.data,
                            hasSearched = true,
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            hasSearched = true,
                            isLoading = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }
}

class CustomerViewModelFactory(
    private val repository: CustomerRepository,
    private val kode: String = "",
    private val token: String = "",
    private val clock: Clock = Clock.system(WartegConstants.JAKARTA_ZONE)
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(KatalogViewModel::class.java) ->
                KatalogViewModel(repository, clock) as T
            modelClass.isAssignableFrom(CheckoutViewModel::class.java) ->
                CheckoutViewModel(repository, clock) as T
            modelClass.isAssignableFrom(PembayaranViewModel::class.java) ->
                PembayaranViewModel(repository, kode, token) as T
            modelClass.isAssignableFrom(InvoiceViewModel::class.java) ->
                InvoiceViewModel(repository, kode, token) as T
            modelClass.isAssignableFrom(CekStatusViewModel::class.java) ->
                CekStatusViewModel(repository) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
