package com.wartegpaksanam.app.feature.pos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.wartegpaksanam.app.core.network.ApiResult
import com.wartegpaksanam.app.core.util.BusinessRules
import com.wartegpaksanam.app.core.util.PosPaymentCalcResult
import com.wartegpaksanam.app.core.util.WartegConstants
import com.wartegpaksanam.app.data.model.CatalogMenuItemDto
import com.wartegpaksanam.app.data.model.CreatePosTransactionItemRequestDto
import com.wartegpaksanam.app.data.model.CreatePosTransactionRequestDto
import com.wartegpaksanam.app.data.model.PosSummaryDto
import com.wartegpaksanam.app.data.model.PosTransactionDto
import com.wartegpaksanam.app.data.model.StoreConfigDto
import com.wartegpaksanam.app.data.repository.AdminRepository
import com.wartegpaksanam.app.data.repository.PosRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.util.Locale

enum class PosOrderType(val apiValue: String, val label: String) {
    DINE_IN("dine_in", "Makan di Tempat"),
    BUNGKUS("bungkus", "Bungkus")
}

enum class PosPaymentMethod(val apiValue: String, val label: String) {
    TUNAI("tunai", "Tunai"),
    QRIS("qris", "QRIS")
}

data class PosCategoryOption(
    val key: String,
    val label: String
)

val POS_CATEGORIES: List<PosCategoryOption> = listOf(
    PosCategoryOption("semua", "Semua"),
    PosCategoryOption("paket", "Paket"),
    PosCategoryOption("nasi", "Nasi"),
    PosCategoryOption("lauk", "Lauk"),
    PosCategoryOption("sayur", "Sayur")
)

data class PosCartItem(
    val menu: CatalogMenuItemDto,
    val jumlah: Int
) {
    val subtotal: Int
        get() = (menu.harga.toLong() * jumlah.toLong()).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}

data class FastPosUiState(
    val todayIso: String = "",
    val isLoading: Boolean = true,
    val isHistoryLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val isManageHabisMode: Boolean = false,
    val togglingMenuIds: Set<Long> = emptySet(),
    val menus: List<CatalogMenuItemDto> = emptyList(),
    val config: StoreConfigDto? = null,
    val selectedCategory: String = "semua",
    val searchQuery: String = "",
    val cartQuantities: Map<Long, Int> = emptyMap(),
    val tipePesanan: PosOrderType = PosOrderType.DINE_IN,
    val metodeBayar: PosPaymentMethod = PosPaymentMethod.TUNAI,
    val cashInput: String = "",
    val catatan: String = "",
    val showCheckoutSheet: Boolean = false,
    val showHistorySheet: Boolean = false,
    val activeStrukTransaction: PosTransactionDto? = null,
    val todayTransactions: List<PosTransactionDto> = emptyList(),
    val todaySummary: PosSummaryDto = PosSummaryDto(),
    val errorMessage: String? = null,
    val checkoutErrorMessage: String? = null,
    val feedbackMessage: String? = null
) {
    val cartItems: List<PosCartItem>
        get() = menus.mapNotNull { menu ->
            val qty = cartQuantities[menu.id] ?: 0
            if (qty > 0 && menu.aktif && menu.tersediaHariIni) {
                PosCartItem(menu = menu, jumlah = qty)
            } else {
                null
            }
        }

    val totalItem: Int
        get() = cartItems.sumOf { it.jumlah }

    val totalHarga: Int
        get() = cartItems.sumOf { it.subtotal.toLong() }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    val uangDiterimaTunai: Int
        get() = cashInput.filter { it.isDigit() }.take(9).toIntOrNull() ?: 0

    val paymentCalc: PosPaymentCalcResult
        get() = BusinessRules.calculatePosChange(
            metode = metodeBayar.apiValue,
            totalHarga = totalHarga,
            uangDiterima = if (metodeBayar == PosPaymentMethod.QRIS) totalHarga else uangDiterimaTunai
        )

    val filteredMenus: List<CatalogMenuItemDto>
        get() {
            val query = searchQuery.trim().lowercase(Locale.ROOT)
            return menus.filter { menu ->
                if (!menu.aktif) return@filter false
                val matchesCategory = matchesPosCategory(menu, selectedCategory)
                val matchesQuery = query.isEmpty() ||
                    menu.nama.lowercase(Locale.ROOT).contains(query) ||
                    (menu.deskripsi?.lowercase(Locale.ROOT)?.contains(query) == true)
                matchesCategory && matchesQuery
            }
        }
}

private fun matchesPosCategory(menu: CatalogMenuItemDto, categoryKey: String): Boolean {
    val key = categoryKey.trim().lowercase(Locale.ROOT)
    if (key.isEmpty() || key == "semua") return true
    val kategori = menu.kategori.trim().lowercase(Locale.ROOT)
    return if (key == "paket") {
        kategori.startsWith("paket")
    } else {
        kategori == key
    }
}

private fun summarizePosTransactions(transactions: List<PosTransactionDto>): PosSummaryDto {
    var totalItem = 0
    var omzetTunai = 0
    var omzetQris = 0
    var totalOmzet = 0
    for (tx in transactions) {
        val items = maxOf(0, tx.totalItem)
        val harga = maxOf(0, tx.totalHarga)
        totalItem += items
        totalOmzet += harga
        when (tx.metodeBayar.trim().lowercase(Locale.ROOT)) {
            "tunai" -> omzetTunai += harga
            "qris" -> omzetQris += harga
        }
    }
    return PosSummaryDto(
        jumlahTransaksi = transactions.size,
        totalItem = totalItem,
        omzetTunai = omzetTunai,
        omzetQris = omzetQris,
        totalOmzet = totalOmzet
    )
}

/**
 * ViewModel modul Kasir Harian (Fast POS).
 * Terisolasi penuh dari pesanan katering dan kuota harian 120 box.
 * Ketersediaan item hanya bergantung pada `tersediaHariIni` untuk tanggal `Asia/Jakarta` hari ini.
 */
class FastPosViewModel(
    private val posRepository: PosRepository,
    private val adminRepository: AdminRepository,
    private val clock: Clock = Clock.system(WartegConstants.JAKARTA_ZONE)
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        FastPosUiState(todayIso = BusinessRules.jakartaToday(clock).toString())
    )
    val uiState: StateFlow<FastPosUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    private fun currentTodayIso(): String = BusinessRules.jakartaToday(clock).toString()

    fun refresh() {
        val todayIso = currentTodayIso()
        viewModelScope.launch {
            _uiState.update { it.copy(todayIso = todayIso, isLoading = true, errorMessage = null) }
            coroutineScope {
                val catalogDeferred = async { posRepository.getPosCatalog() }
                val historyDeferred = async { posRepository.getPosTransactions(todayIso) }

                val catalogResult = catalogDeferred.await()
                val historyResult = historyDeferred.await()

                _uiState.update { state ->
                    val nextMenus = if (catalogResult is ApiResult.Success) {
                        catalogResult.data.menus.filter { it.aktif }
                    } else {
                        state.menus
                    }
                    val nextConfig = if (catalogResult is ApiResult.Success) {
                        catalogResult.data.config ?: state.config
                    } else {
                        state.config
                    }
                    val availableIds = nextMenus
                        .filter { it.aktif && it.tersediaHariIni }
                        .map { it.id }
                        .toSet()
                    val prunedCart = if (catalogResult is ApiResult.Success) {
                        state.cartQuantities.filterKeys { it in availableIds }
                    } else {
                        state.cartQuantities
                    }

                    val nextTransactions = if (historyResult is ApiResult.Success) {
                        historyResult.data.transactions
                    } else {
                        state.todayTransactions
                    }
                    val nextSummary = if (historyResult is ApiResult.Success) {
                        historyResult.data.summary
                    } else {
                        state.todaySummary
                    }

                    val err = (catalogResult as? ApiResult.Error)?.message
                        ?: (historyResult as? ApiResult.Error)?.message

                    state.copy(
                        todayIso = todayIso,
                        isLoading = false,
                        menus = nextMenus,
                        config = nextConfig,
                        cartQuantities = prunedCart,
                        todayTransactions = nextTransactions,
                        todaySummary = nextSummary,
                        errorMessage = err
                    )
                }
            }
        }
    }

    fun refreshHistory() {
        val todayIso = currentTodayIso()
        viewModelScope.launch {
            _uiState.update { it.copy(todayIso = todayIso, isHistoryLoading = true) }
            when (val result = posRepository.getPosTransactions(todayIso)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        isHistoryLoading = false,
                        todayTransactions = result.data.transactions,
                        todaySummary = result.data.summary
                    )
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(
                        isHistoryLoading = false,
                        feedbackMessage = result.message
                    )
                }
            }
        }
    }

    fun selectCategory(categoryKey: String) {
        _uiState.update { it.copy(selectedCategory = categoryKey) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun toggleManageHabisMode() {
        _uiState.update { it.copy(isManageHabisMode = !it.isManageHabisMode) }
    }

    fun toggleMenuAvailability(menu: CatalogMenuItemDto) {
        if (menu.id in _uiState.value.togglingMenuIds) return
        val todayIso = currentTodayIso()
        val targetAvailable = !menu.tersediaHariIni

        viewModelScope.launch {
            _uiState.update { it.copy(togglingMenuIds = it.togglingMenuIds + menu.id) }
            when (
                val result = adminRepository.toggleDailyMenu(
                    tanggal = todayIso,
                    menuId = menu.id,
                    tersedia = targetAvailable
                )
            ) {
                is ApiResult.Success -> {
                    val resolvedAvailable = result.data.tersedia ?: targetAvailable
                    _uiState.update { state ->
                        val updatedMenus = state.menus.map { item ->
                            if (item.id == menu.id) item.copy(tersediaHariIni = resolvedAvailable) else item
                        }
                        val updatedCart = if (!resolvedAvailable) {
                            state.cartQuantities - menu.id
                        } else {
                            state.cartQuantities
                        }
                        val msg = if (resolvedAvailable) {
                            "${menu.nama} tersedia kembali hari ini."
                        } else {
                            "${menu.nama} ditandai habis untuk hari ini."
                        }
                        state.copy(
                            togglingMenuIds = state.togglingMenuIds - menu.id,
                            menus = updatedMenus,
                            cartQuantities = updatedCart,
                            checkoutErrorMessage = null,
                            feedbackMessage = msg
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            togglingMenuIds = it.togglingMenuIds - menu.id,
                            feedbackMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun addOrIncrementMenu(menu: CatalogMenuItemDto) {
        if (!menu.aktif || !menu.tersediaHariIni) {
            val msg = if (!menu.aktif) {
                "${menu.nama} tidak aktif dan tidak dapat dipesan."
            } else {
                "${menu.nama} sedang habis hari ini."
            }
            _uiState.update { it.copy(feedbackMessage = msg) }
            return
        }
        val current = _uiState.value.cartQuantities[menu.id] ?: 0
        setMenuQuantity(menu, current + 1)
    }

    fun decrementMenu(menu: CatalogMenuItemDto) {
        val current = _uiState.value.cartQuantities[menu.id] ?: 0
        if (current <= 0) return
        setMenuQuantity(menu, current - 1)
    }

    fun setMenuQuantity(menu: CatalogMenuItemDto, qty: Int) {
        if (qty <= 0) {
            _uiState.update { state ->
                val nextCart = state.cartQuantities - menu.id
                state.copy(
                    cartQuantities = nextCart,
                    showCheckoutSheet = if (nextCart.isEmpty()) false else state.showCheckoutSheet,
                    checkoutErrorMessage = null
                )
            }
            return
        }
        if (!menu.aktif || !menu.tersediaHariIni) {
            val msg = if (!menu.aktif) {
                "${menu.nama} tidak aktif dan tidak dapat dipesan."
            } else {
                "${menu.nama} sedang habis hari ini."
            }
            _uiState.update { it.copy(feedbackMessage = msg) }
            return
        }
        _uiState.update { state ->
            state.copy(
                cartQuantities = state.cartQuantities + (menu.id to qty),
                checkoutErrorMessage = null
            )
        }
    }

    fun clearCart() {
        _uiState.update {
            it.copy(
                cartQuantities = emptyMap(),
                cashInput = "",
                catatan = "",
                showCheckoutSheet = false,
                checkoutErrorMessage = null
            )
        }
    }

    fun selectOrderType(type: PosOrderType) {
        _uiState.update { it.copy(tipePesanan = type) }
    }

    fun selectPaymentMethod(method: PosPaymentMethod) {
        _uiState.update { it.copy(metodeBayar = method, checkoutErrorMessage = null) }
    }

    fun onCashInputChange(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(9)
        _uiState.update { it.copy(cashInput = digits, checkoutErrorMessage = null) }
    }

    fun setCashPreset(amount: Int) {
        _uiState.update {
            it.copy(
                cashInput = amount.coerceAtLeast(0).toString(),
                checkoutErrorMessage = null
            )
        }
    }

    fun onCatatanChange(value: String) {
        _uiState.update { it.copy(catatan = value.take(300)) }
    }

    fun openCheckoutSheet() {
        val state = _uiState.value
        if (state.cartItems.isEmpty()) {
            _uiState.update { it.copy(feedbackMessage = "Pilih minimal satu menu terlebih dahulu.") }
            return
        }
        _uiState.update { it.copy(showCheckoutSheet = true, checkoutErrorMessage = null) }
    }

    fun dismissCheckoutSheet() {
        if (_uiState.value.isSubmitting) return
        _uiState.update { it.copy(showCheckoutSheet = false, checkoutErrorMessage = null) }
    }

    fun openHistorySheet() {
        _uiState.update { it.copy(showHistorySheet = true) }
        refreshHistory()
    }

    fun dismissHistorySheet() {
        _uiState.update { it.copy(showHistorySheet = false) }
    }

    fun openStruk(tx: PosTransactionDto) {
        _uiState.update { it.copy(activeStrukTransaction = tx) }
    }

    fun dismissStruk() {
        _uiState.update { it.copy(activeStrukTransaction = null) }
    }

    fun startNewTransaction() {
        _uiState.update {
            it.copy(
                activeStrukTransaction = null,
                cartQuantities = emptyMap(),
                cashInput = "",
                catatan = "",
                showCheckoutSheet = false,
                checkoutErrorMessage = null
            )
        }
    }

    fun submitTransaction() {
        val state = _uiState.value
        if (state.isSubmitting) return
        val cartItems = state.cartItems
        if (cartItems.isEmpty()) {
            _uiState.update { it.copy(checkoutErrorMessage = "Keranjang kasir masih kosong.") }
            return
        }

        val calc = state.paymentCalc
        if (!calc.valid) {
            _uiState.update {
                it.copy(checkoutErrorMessage = calc.message ?: "Nominal pembayaran tidak valid.")
            }
            return
        }

        val request = CreatePosTransactionRequestDto(
            tipePesanan = state.tipePesanan.apiValue,
            metodeBayar = state.metodeBayar.apiValue,
            uangDiterima = calc.uangDiterima,
            catatan = state.catatan.trim().take(300),
            items = cartItems.map { item ->
                CreatePosTransactionItemRequestDto(
                    menuId = item.menu.id,
                    jumlah = item.jumlah
                )
            }
        )

        val todayIso = currentTodayIso()
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, checkoutErrorMessage = null) }
            when (val result = posRepository.createPosTransaction(request)) {
                is ApiResult.Success -> {
                    val createdTx = result.data
                    _uiState.update { current ->
                        val updatedList = listOf(createdTx) +
                            current.todayTransactions.filterNot { it.id == createdTx.id }
                        current.copy(
                            todayIso = todayIso,
                            isSubmitting = false,
                            cartQuantities = emptyMap(),
                            cashInput = "",
                            catatan = "",
                            showCheckoutSheet = false,
                            checkoutErrorMessage = null,
                            activeStrukTransaction = createdTx,
                            todayTransactions = updatedList,
                            todaySummary = summarizePosTransactions(updatedList)
                        )
                    }

                    // Sinkronkan riwayat server tanpa membatalkan struk jika reload gagal atau stub kosong.
                    val synced = posRepository.getPosTransactions(todayIso)
                    if (synced is ApiResult.Success && synced.data.transactions.any { it.id == createdTx.id }) {
                        _uiState.update { current ->
                            current.copy(
                                todayTransactions = synced.data.transactions,
                                todaySummary = synced.data.summary
                            )
                        }
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            checkoutErrorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}

class FastPosViewModelFactory(
    private val posRepository: PosRepository,
    private val adminRepository: AdminRepository,
    private val clock: Clock = Clock.system(WartegConstants.JAKARTA_ZONE)
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FastPosViewModel::class.java)) {
            return FastPosViewModel(posRepository, adminRepository, clock) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
