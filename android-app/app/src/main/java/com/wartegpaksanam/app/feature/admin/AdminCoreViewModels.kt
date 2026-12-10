package com.wartegpaksanam.app.feature.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.wartegpaksanam.app.BuildConfig
import com.wartegpaksanam.app.core.datastore.UserPreferencesDataStore
import com.wartegpaksanam.app.core.network.ApiResult
import com.wartegpaksanam.app.core.network.DynamicBaseUrlInterceptor
import com.wartegpaksanam.app.core.util.BusinessRules
import com.wartegpaksanam.app.core.util.Formatters
import com.wartegpaksanam.app.core.util.WaAdminEvent
import com.wartegpaksanam.app.core.util.WartegConstants
import com.wartegpaksanam.app.data.model.AdminUserDto
import com.wartegpaksanam.app.data.model.DashboardResponseDto
import com.wartegpaksanam.app.data.model.OrderWithDetailsDto
import com.wartegpaksanam.app.data.model.PosSummaryDto
import com.wartegpaksanam.app.data.model.PosTransactionsListResponseDto
import com.wartegpaksanam.app.data.model.RecapResponseDto
import com.wartegpaksanam.app.data.repository.AdminRepository
import com.wartegpaksanam.app.data.repository.PosRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.YearMonth

/**
 * Mengembalikan `true` hanya apabila pesanan memiliki URL bukti pembayaran asli yang non-null dan non-blank.
 */
fun canApprovePayment(order: OrderWithDetailsDto): Boolean =
    !order.buktiBayarUrl.isNullOrBlank()

/**
 * Mengembalikan daftar status dapur berikutnya yang valid sesuai RPC `admin_ubah_status_pesanan`.
 * Tidak pernah mengembalikan `"Dikonfirmasi"` maupun `"Menunggu Konfirmasi"`.
 */
fun validNextKitchenStatuses(currentStatus: String, isPaid: Boolean): List<String> {
    val normalized = currentStatus.trim()
    if (normalized == "Selesai" || normalized == "Dibatalkan") {
        return emptyList()
    }
    return buildList {
        if (isPaid && normalized != "Sedang Dimasak" && normalized != "Siap Diambil") {
            add("Sedang Dimasak")
        }
        if (isPaid && normalized != "Siap Diambil") {
            add("Siap Diambil")
        }
        if (isPaid) {
            add("Selesai")
        }
        add("Dibatalkan")
    }
}

fun resolveWaEventForOrder(order: OrderWithDetailsDto): WaAdminEvent? {
    if (order.status == "Dibatalkan") return null
    if (order.statusBayar == "ditolak") return WaAdminEvent.DITOLAK
    if (!Formatters.isPaidStatus(order.statusBayar)) return null
    return when (order.status) {
        "Siap Diambil" -> WaAdminEvent.SIAP_DIAMBIL
        "Sedang Dimasak" -> WaAdminEvent.DIMASAK
        "Selesai" -> WaAdminEvent.SELESAI
        else -> WaAdminEvent.LUNAS
    }
}

data class ServerPreset(
    val label: String,
    val url: String
)

val ADMIN_SERVER_PRESETS: List<ServerPreset> = listOf(
    ServerPreset(label = "Server Produksi (Vercel)", url = BuildConfig.DEFAULT_BASE_URL),
    ServerPreset(label = "Emulator Lokal (10.0.2.2)", url = "http://10.0.2.2:3000"),
    ServerPreset(label = "Localhost (127.0.0.1)", url = "http://127.0.0.1:3000")
)

data class AdminLoginUiState(
    val username: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val serverUrl: String = BuildConfig.DEFAULT_BASE_URL,
    val showServerDialog: Boolean = false,
    val serverUrlInput: String = BuildConfig.DEFAULT_BASE_URL,
    val serverUrlError: String? = null,
    val feedbackMessage: String? = null,
    val loginSuccess: Boolean = false
)

class AdminLoginViewModel(
    private val adminRepository: AdminRepository,
    private val preferences: UserPreferencesDataStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AdminLoginUiState(serverUrl = preferences.currentBaseUrl())
    )
    val uiState: StateFlow<AdminLoginUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.baseUrlFlow.collect { url ->
                _uiState.update { it.copy(serverUrl = url) }
            }
        }
    }

    fun onUsernameChange(value: String) {
        _uiState.update { it.copy(username = value, errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun openServerDialog() {
        _uiState.update {
            it.copy(
                showServerDialog = true,
                serverUrlInput = it.serverUrl,
                serverUrlError = null
            )
        }
    }

    fun dismissServerDialog() {
        _uiState.update { it.copy(showServerDialog = false, serverUrlError = null) }
    }

    fun onServerUrlInputChange(value: String) {
        _uiState.update { it.copy(serverUrlInput = value, serverUrlError = null) }
    }

    fun selectServerPreset(url: String) {
        _uiState.update { it.copy(serverUrlInput = url, serverUrlError = null) }
    }

    fun saveServerUrl() {
        val raw = _uiState.value.serverUrlInput.trim()
        val parsed = DynamicBaseUrlInterceptor.parseHttpUrl(raw)
        if (raw.isEmpty() || parsed == null || parsed.host.isBlank()) {
            _uiState.update {
                it.copy(serverUrlError = "Format URL server tidak valid. Contoh: https://domain.com atau http://10.0.2.2:3000")
            }
            return
        }
        viewModelScope.launch {
            runCatching {
                preferences.setBaseUrl(raw)
            }.onSuccess {
                val updated = preferences.currentBaseUrl()
                _uiState.update {
                    it.copy(
                        serverUrl = updated,
                        showServerDialog = false,
                        serverUrlError = null,
                        feedbackMessage = "Alamat server diubah ke $updated"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(serverUrlError = err.message ?: "Gagal menyimpan alamat server.")
                }
            }
        }
    }

    fun submitLogin() {
        val current = _uiState.value
        val cleanUser = current.username.trim()
        if (cleanUser.isEmpty() || current.password.isEmpty()) {
            _uiState.update {
                it.copy(errorMessage = "Username dan password wajib diisi.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = adminRepository.login(cleanUser, current.password)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            password = "",
                            loginSuccess = true,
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

    fun consumeLoginSuccess() {
        _uiState.update { it.copy(loginSuccess = false) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}

class AdminShellViewModel(
    private val adminRepository: AdminRepository
) : ViewModel() {

    val currentAdmin: StateFlow<AdminUserDto?> = adminRepository.adminSessionFlow
        .map { it?.admin }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    private val _isLoggingOut = MutableStateFlow(false)
    val isLoggingOut: StateFlow<Boolean> = _isLoggingOut.asStateFlow()

    fun logout(onComplete: () -> Unit) {
        if (_isLoggingOut.value) return
        viewModelScope.launch {
            _isLoggingOut.value = true
            try {
                adminRepository.logout()
            } finally {
                _isLoggingOut.value = false
                onComplete()
            }
        }
    }
}

data class DashboardUiState(
    val tanggal: String,
    val todayDate: String,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val dashboard: DashboardResponseDto? = null,
    val posSummary: PosSummaryDto? = null,
    val posSummaryError: String? = null
)

class DashboardViewModel(
    private val adminRepository: AdminRepository,
    private val posRepository: PosRepository,
    private val clock: Clock = Clock.system(WartegConstants.JAKARTA_ZONE)
) : ViewModel() {

    private val todayIso: String = BusinessRules.jakartaToday(clock).toString()
    private val initialTanggal: String = BusinessRules.minPickupDate(clock).toString()

    private val _uiState = MutableStateFlow(
        DashboardUiState(
            tanggal = initialTanggal,
            todayDate = todayIso
        )
    )
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private var lastLoadedTanggal: String? = null

    init {
        loadDashboard(initialTanggal)
    }

    fun selectDate(isoDate: String) {
        val clean = isoDate.trim()
        if (clean.isEmpty()) return
        _uiState.update { it.copy(tanggal = clean) }
        loadDashboard(clean)
    }

    fun refresh() {
        loadDashboard(_uiState.value.tanggal)
    }

    private fun loadDashboard(tanggal: String) {
        val keepExistingDash = lastLoadedTanggal == tanggal
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    posSummaryError = null,
                    dashboard = if (keepExistingDash) it.dashboard else null
                )
            }
            coroutineScope {
                val dashDeferred = async { adminRepository.getDashboard(tanggal) }
                val posDeferred = async { posRepository.getPosTransactions(todayIso) }

                val dashResult = dashDeferred.await()
                val posResult = posDeferred.await()

                if (dashResult is ApiResult.Success) {
                    lastLoadedTanggal = tanggal
                }

                _uiState.update { state ->
                    val updatedDash = when (dashResult) {
                        is ApiResult.Success -> dashResult.data
                        is ApiResult.Error -> if (lastLoadedTanggal == tanggal) state.dashboard else null
                    }
                    val dashErr = (dashResult as? ApiResult.Error)?.message
                    val updatedPos = (posResult as? ApiResult.Success)?.data?.summary ?: state.posSummary
                    val posErr = (posResult as? ApiResult.Error)?.message
                    state.copy(
                        isLoading = false,
                        dashboard = updatedDash,
                        errorMessage = dashErr,
                        posSummary = updatedPos,
                        posSummaryError = posErr
                    )
                }
            }
        }
    }
}

data class VerifikasiFilterTab(
    val key: String,
    val label: String
)

val VERIFIKASI_FILTER_TABS: List<VerifikasiFilterTab> = listOf(
    VerifikasiFilterTab("menunggu_verifikasi", "Menunggu Verifikasi"),
    VerifikasiFilterTab("berhasil", "Lunas"),
    VerifikasiFilterTab("ditolak", "Ditolak"),
    VerifikasiFilterTab("semua", "Semua")
)

data class VerifikasiUiState(
    val selectedFilter: String = "menunggu_verifikasi",
    val orders: List<OrderWithDetailsDto> = emptyList(),
    val isLoading: Boolean = true,
    val processingOrderId: Long? = null,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null,
    val rejectTarget: OrderWithDetailsDto? = null,
    val rejectReason: String = "",
    val rejectReasonError: String? = null,
    val zoomImageUrl: String? = null
)

class VerifikasiViewModel(
    private val adminRepository: AdminRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(VerifikasiUiState())
    val uiState: StateFlow<VerifikasiUiState> = _uiState.asStateFlow()

    init {
        loadOrders("menunggu_verifikasi")
    }

    fun selectFilter(filterKey: String) {
        if (_uiState.value.selectedFilter == filterKey) return
        _uiState.update { it.copy(selectedFilter = filterKey) }
        loadOrders(filterKey)
    }

    fun refresh() {
        loadOrders(_uiState.value.selectedFilter)
    }

    private fun loadOrders(filterKey: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val statusBayarParam = filterKey.takeUnless { it == "semua" }
            when (val result = adminRepository.getOrders(statusBayar = statusBayarParam)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            orders = result.data,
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

    fun approvePayment(order: OrderWithDetailsDto) {
        if (!canApprovePayment(order)) {
            _uiState.update {
                it.copy(
                    errorMessage = "Tidak dapat menyetujui pesanan ${order.kode} karena bukti pembayaran asli belum diunggah."
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    processingOrderId = order.id,
                    errorMessage = null,
                    feedbackMessage = null
                )
            }
            when (val result = adminRepository.verifyOrderPayment(orderId = order.id, aksi = "terima")) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            processingOrderId = null,
                            feedbackMessage = "Pembayaran ${order.kode} berhasil disetujui LUNAS."
                        )
                    }
                    loadOrders(_uiState.value.selectedFilter)
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            processingOrderId = null,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun openRejectDialog(order: OrderWithDetailsDto) {
        _uiState.update {
            it.copy(
                rejectTarget = order,
                rejectReason = "",
                rejectReasonError = null
            )
        }
    }

    fun dismissRejectDialog() {
        _uiState.update {
            it.copy(
                rejectTarget = null,
                rejectReason = "",
                rejectReasonError = null
            )
        }
    }

    fun onRejectReasonChange(reason: String) {
        _uiState.update { it.copy(rejectReason = reason, rejectReasonError = null) }
    }

    fun submitReject() {
        val state = _uiState.value
        val target = state.rejectTarget ?: return
        val cleanReason = state.rejectReason.trim()
        if (cleanReason.isEmpty()) {
            _uiState.update { it.copy(rejectReasonError = "Alasan penolakan wajib diisi.") }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    processingOrderId = target.id,
                    errorMessage = null,
                    feedbackMessage = null
                )
            }
            when (
                val result = adminRepository.verifyOrderPayment(
                    orderId = target.id,
                    aksi = "tolak",
                    alasan = cleanReason
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            processingOrderId = null,
                            rejectTarget = null,
                            rejectReason = "",
                            rejectReasonError = null,
                            feedbackMessage = "Bukti pembayaran ${target.kode} ditolak."
                        )
                    }
                    loadOrders(_uiState.value.selectedFilter)
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            processingOrderId = null,
                            rejectReasonError = result.message
                        )
                    }
                }
            }
        }
    }

    fun openZoomImage(url: String) {
        if (url.isBlank()) return
        _uiState.update { it.copy(zoomImageUrl = url) }
    }

    fun dismissZoomImage() {
        _uiState.update { it.copy(zoomImageUrl = null) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}

data class PemesanUiState(
    val tanggalFilter: String = "",
    val statusFilter: String = "",
    val statusBayarFilter: String = "",
    val searchQuery: String = "",
    val orders: List<OrderWithDetailsDto> = emptyList(),
    val isLoading: Boolean = true,
    val updatingOrderId: Long? = null,
    val selectedOrder: OrderWithDetailsDto? = null,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
)

class PemesanViewModel(
    private val adminRepository: AdminRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PemesanUiState())
    val uiState: StateFlow<PemesanUiState> = _uiState.asStateFlow()

    init {
        loadOrders()
    }

    fun onTanggalFilterChange(tanggal: String) {
        _uiState.update { it.copy(tanggalFilter = tanggal) }
        loadOrders()
    }

    fun onStatusFilterChange(status: String) {
        _uiState.update { it.copy(statusFilter = status) }
        loadOrders()
    }

    fun onStatusBayarFilterChange(statusBayar: String) {
        _uiState.update { it.copy(statusBayarFilter = statusBayar) }
        loadOrders()
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun applySearch() {
        loadOrders()
    }

    fun resetFilters() {
        _uiState.update {
            it.copy(
                tanggalFilter = "",
                statusFilter = "",
                statusBayarFilter = "",
                searchQuery = ""
            )
        }
        loadOrders()
    }

    fun loadOrders() {
        val current = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (
                val result = adminRepository.getOrders(
                    tanggal = current.tanggalFilter.takeIf { it.isNotBlank() },
                    status = current.statusFilter.takeIf { it.isNotBlank() },
                    statusBayar = current.statusBayarFilter.takeIf { it.isNotBlank() },
                    query = current.searchQuery.takeIf { it.isNotBlank() }
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update { state ->
                        val refreshedSelected = state.selectedOrder?.let { sel ->
                            result.data.firstOrNull { it.id == sel.id }
                        }
                        state.copy(
                            orders = result.data,
                            isLoading = false,
                            errorMessage = null,
                            selectedOrder = refreshedSelected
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

    fun updateOrderStatus(order: OrderWithDetailsDto, newStatus: String) {
        val allowed = validNextKitchenStatuses(
            currentStatus = order.status,
            isPaid = Formatters.isPaidStatus(order.statusBayar)
        )
        if (newStatus !in allowed) {
            _uiState.update {
                it.copy(errorMessage = "Transisi status '$newStatus' tidak diizinkan untuk pesanan ${order.kode}.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    updatingOrderId = order.id,
                    errorMessage = null,
                    feedbackMessage = null
                )
            }
            when (val result = adminRepository.updateOrderStatus(order.id, newStatus)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            updatingOrderId = null,
                            feedbackMessage = "Status ${order.kode} diubah menjadi $newStatus."
                        )
                    }
                    loadOrders()
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            updatingOrderId = null,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun selectOrder(order: OrderWithDetailsDto) {
        _uiState.update { it.copy(selectedOrder = order) }
    }

    fun dismissOrderDetail() {
        _uiState.update { it.copy(selectedOrder = null) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}

enum class RekapSegment(val label: String) {
    KATERING("Rekap Katering"),
    POS("Rekap Kasir POS")
}

data class RekapUiState(
    val selectedSegment: RekapSegment = RekapSegment.KATERING,
    val bulan: String,
    val tanggal: String,
    val todayDate: String,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val recap: RecapResponseDto? = null,
    val posTransactions: PosTransactionsListResponseDto? = null
)

class RekapViewModel(
    private val adminRepository: AdminRepository,
    private val posRepository: PosRepository,
    private val clock: Clock = Clock.system(WartegConstants.JAKARTA_ZONE)
) : ViewModel() {

    private val todayIso: String = BusinessRules.jakartaToday(clock).toString()
    private val initialTanggal: String = BusinessRules.minPickupDate(clock).toString()
    private val initialBulan: String = initialTanggal.take(7)

    private val _uiState = MutableStateFlow(
        RekapUiState(
            bulan = initialBulan,
            tanggal = initialTanggal,
            todayDate = todayIso
        )
    )
    val uiState: StateFlow<RekapUiState> = _uiState.asStateFlow()

    private var lastLoadedRecapBulan: String? = null
    private var lastLoadedRecapTanggal: String? = null
    private var lastLoadedPosTanggal: String? = null

    init {
        loadData(initialBulan, initialTanggal)
    }

    fun selectSegment(segment: RekapSegment) {
        _uiState.update { it.copy(selectedSegment = segment) }
    }

    fun selectDate(isoDate: String) {
        val clean = isoDate.trim()
        if (clean.length < 10) return
        val nextBulan = clean.take(7)
        _uiState.update { it.copy(bulan = nextBulan, tanggal = clean) }
        loadData(nextBulan, clean)
    }

    fun shiftMonth(deltaMonths: Long) {
        val currentYm = runCatching { YearMonth.parse(_uiState.value.bulan) }
            .getOrElse { YearMonth.from(BusinessRules.jakartaToday(clock)) }
        val nextYm = currentYm.plusMonths(deltaMonths)
        val nextBulan = nextYm.toString()
        val nextTanggal = nextYm.atDay(1).toString()
        _uiState.update { it.copy(bulan = nextBulan, tanggal = nextTanggal) }
        loadData(nextBulan, nextTanggal)
    }

    fun refresh() {
        val state = _uiState.value
        loadData(state.bulan, state.tanggal)
    }

    private fun loadData(bulan: String, tanggal: String) {
        val keepExistingRecap = lastLoadedRecapBulan == bulan && lastLoadedRecapTanggal == tanggal
        val keepExistingPos = lastLoadedPosTanggal == tanggal
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    recap = if (keepExistingRecap) it.recap else null,
                    posTransactions = if (keepExistingPos) it.posTransactions else null
                )
            }
            coroutineScope {
                val recapDeferred = async { adminRepository.getRecap(bulan = bulan, tanggal = tanggal) }
                val posDeferred = async { posRepository.getPosTransactions(tanggal = tanggal) }

                val recapResult = recapDeferred.await()
                val posResult = posDeferred.await()

                if (recapResult is ApiResult.Success) {
                    lastLoadedRecapBulan = bulan
                    lastLoadedRecapTanggal = tanggal
                }
                if (posResult is ApiResult.Success) {
                    lastLoadedPosTanggal = tanggal
                }

                val err = (recapResult as? ApiResult.Error)?.message
                    ?: (posResult as? ApiResult.Error)?.message

                _uiState.update { state ->
                    val updatedRecap = when (recapResult) {
                        is ApiResult.Success -> recapResult.data
                        is ApiResult.Error ->
                            if (lastLoadedRecapBulan == bulan && lastLoadedRecapTanggal == tanggal) {
                                state.recap
                            } else {
                                null
                            }
                    }
                    val updatedPos = when (posResult) {
                        is ApiResult.Success -> posResult.data
                        is ApiResult.Error ->
                            if (lastLoadedPosTanggal == tanggal) state.posTransactions else null
                    }
                    state.copy(
                        isLoading = false,
                        recap = updatedRecap,
                        posTransactions = updatedPos,
                        errorMessage = err
                    )
                }
            }
        }
    }
}

class AdminCoreViewModelFactory(
    private val adminRepository: AdminRepository,
    private val posRepository: PosRepository,
    private val preferences: UserPreferencesDataStore,
    private val clock: Clock = Clock.system(WartegConstants.JAKARTA_ZONE)
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(AdminLoginViewModel::class.java) ->
                AdminLoginViewModel(adminRepository, preferences) as T
            modelClass.isAssignableFrom(AdminShellViewModel::class.java) ->
                AdminShellViewModel(adminRepository) as T
            modelClass.isAssignableFrom(DashboardViewModel::class.java) ->
                DashboardViewModel(adminRepository, posRepository, clock) as T
            modelClass.isAssignableFrom(VerifikasiViewModel::class.java) ->
                VerifikasiViewModel(adminRepository) as T
            modelClass.isAssignableFrom(PemesanViewModel::class.java) ->
                PemesanViewModel(adminRepository) as T
            modelClass.isAssignableFrom(RekapViewModel::class.java) ->
                RekapViewModel(adminRepository, posRepository, clock) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
