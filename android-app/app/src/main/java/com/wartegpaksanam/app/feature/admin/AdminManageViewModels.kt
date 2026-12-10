package com.wartegpaksanam.app.feature.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.wartegpaksanam.app.core.network.ApiResult
import com.wartegpaksanam.app.core.util.BusinessRules
import com.wartegpaksanam.app.core.util.ValidationResult
import com.wartegpaksanam.app.core.util.WartegConstants
import com.wartegpaksanam.app.data.model.AdminUserDto
import com.wartegpaksanam.app.data.model.CatalogMenuItemDto
import com.wartegpaksanam.app.data.model.CreateAccountRequestDto
import com.wartegpaksanam.app.data.model.DailyQuotaDto
import com.wartegpaksanam.app.data.model.SaveMenuRequestDto
import com.wartegpaksanam.app.data.model.SaveQrisRequestDto
import com.wartegpaksanam.app.data.model.StoreConfigDto
import com.wartegpaksanam.app.data.model.UpdateProfileRequestDto
import com.wartegpaksanam.app.data.repository.AdminRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.Clock

val MENU_CATEGORIES: List<String> = listOf(
    "paket a",
    "paket b",
    "paket c",
    "nasi",
    "lauk",
    "sayur"
)

fun menuCategoryLabel(category: String): String = when (category.trim().lowercase()) {
    "paket a" -> "Paket A"
    "paket b" -> "Paket B"
    "paket c" -> "Paket C"
    "nasi" -> "Nasi"
    "lauk" -> "Lauk"
    "sayur" -> "Sayur"
    else -> category.ifBlank { "-" }
}

enum class OwnerAccessState {
    LOADING,
    GRANTED,
    DENIED
}

fun isOwnerAdmin(admin: AdminUserDto?): Boolean =
    admin?.role?.trim()?.equals("owner", ignoreCase = true) == true

fun resolveOwnerAccessState(admin: AdminUserDto?, isSessionHydrated: Boolean): OwnerAccessState = when {
    admin != null -> if (isOwnerAdmin(admin)) OwnerAccessState.GRANTED else OwnerAccessState.DENIED
    isSessionHydrated -> OwnerAccessState.DENIED
    else -> OwnerAccessState.LOADING
}

data class MenuFormValidation(
    val valid: Boolean,
    val message: String? = null,
    val parsedHarga: Int = 0,
    val parsedStok: Int? = null
)

private val ISO_DATE_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")

fun validateMenuForm(
    nama: String,
    deskripsi: String,
    hargaInput: String,
    kategori: String,
    stokInput: String,
    tanggal: String? = null
): MenuFormValidation {
    val cleanNama = nama.trim()
    if (cleanNama.length < 2) {
        return MenuFormValidation(valid = false, message = "Nama menu minimal 2 karakter.")
    }
    if (cleanNama.length > 120) {
        return MenuFormValidation(valid = false, message = "Nama menu maksimal 120 karakter.")
    }

    val cleanDeskripsi = deskripsi.trim()
    if (cleanDeskripsi.length > 400) {
        return MenuFormValidation(valid = false, message = "Deskripsi menu maksimal 400 karakter.")
    }

    val parsedHarga = hargaInput.trim().toIntOrNull()
    if (parsedHarga == null || parsedHarga <= 0) {
        return MenuFormValidation(valid = false, message = "Harga menu harus lebih dari Rp 0.")
    }

    val cleanKategori = kategori.trim().lowercase()
    if (cleanKategori !in MENU_CATEGORIES) {
        return MenuFormValidation(valid = false, message = "Kategori menu tidak valid.")
    }

    val cleanStokInput = stokInput.trim()
    val parsedStok = if (cleanStokInput.isEmpty()) {
        null
    } else {
        val value = cleanStokInput.toIntOrNull()
        if (value == null || value !in 0..WartegConstants.STOK_MAKS) {
            return MenuFormValidation(
                valid = false,
                message = "Stok harian harus berada di rentang 0 sampai ${WartegConstants.STOK_MAKS}."
            )
        }
        value
    }

    val cleanTanggal = tanggal?.trim()?.takeIf { it.isNotEmpty() }
    if (cleanTanggal != null && !ISO_DATE_REGEX.matches(cleanTanggal)) {
        return MenuFormValidation(valid = false, message = "Format tanggal menu harus YYYY-MM-DD.")
    }

    return MenuFormValidation(
        valid = true,
        parsedHarga = parsedHarga,
        parsedStok = parsedStok
    )
}

data class QrisFormValidation(
    val valid: Boolean,
    val message: String? = null,
    val parsedBatasJam: Int = 24
)

fun validateQrisConfigForm(
    namaMerchant: String,
    nmid: String,
    instruksi: String,
    batasBayarJamInput: String
): QrisFormValidation {
    val cleanMerchant = namaMerchant.trim()
    if (cleanMerchant.length < 2 || cleanMerchant.length > 120) {
        return QrisFormValidation(valid = false, message = "Nama merchant wajib diisi (2–120 karakter).")
    }

    val cleanNmid = nmid.trim()
    if (cleanNmid.length < 3 || cleanNmid.length > 80) {
        return QrisFormValidation(valid = false, message = "NMID wajib diisi (3–80 karakter).")
    }

    val cleanInstruksi = instruksi.trim()
    if (cleanInstruksi.length < 10 || cleanInstruksi.length > 1000) {
        return QrisFormValidation(valid = false, message = "Instruksi pembayaran minimal 10 karakter.")
    }

    val batasJam = batasBayarJamInput.trim().toIntOrNull()
    if (batasJam == null || batasJam !in 1..72) {
        return QrisFormValidation(valid = false, message = "Batas waktu bayar harus antara 1 sampai 72 jam.")
    }

    return QrisFormValidation(valid = true, parsedBatasJam = batasJam)
}

fun validateCreateAccountForm(
    username: String,
    nama: String,
    password: String,
    role: String
): ValidationResult {
    val cleanUsername = username.trim()
    if (cleanUsername.length < 3) {
        return ValidationResult(valid = false, message = "Username minimal 3 karakter.")
    }
    if (cleanUsername.length > 50) {
        return ValidationResult(valid = false, message = "Username maksimal 50 karakter.")
    }

    val cleanNama = nama.trim()
    if (cleanNama.length < 2) {
        return ValidationResult(valid = false, message = "Nama lengkap minimal 2 karakter.")
    }
    if (cleanNama.length > 100) {
        return ValidationResult(valid = false, message = "Nama lengkap maksimal 100 karakter.")
    }

    if (password.length < 6) {
        return ValidationResult(valid = false, message = "Password minimal 6 karakter.")
    }
    if (password.length > 100) {
        return ValidationResult(valid = false, message = "Password maksimal 100 karakter.")
    }

    val cleanRole = role.trim().lowercase()
    if (cleanRole != "admin" && cleanRole != "owner") {
        return ValidationResult(valid = false, message = "Role akun harus 'admin' atau 'owner'.")
    }

    return ValidationResult(valid = true)
}

fun canDeleteAccount(targetAccountId: Long, currentAdminId: Long?): ValidationResult {
    if (targetAccountId <= 0L) {
        return ValidationResult(valid = false, message = "ID akun tidak valid.")
    }
    if (currentAdminId != null && targetAccountId == currentAdminId) {
        return ValidationResult(
            valid = false,
            message = "Akun yang sedang aktif login tidak dapat dihapus."
        )
    }
    return ValidationResult(valid = true)
}

fun validateProfileForm(
    nama: String,
    username: String,
    jabatan: String,
    email: String,
    noHp: String
): ValidationResult {
    val cleanNama = nama.trim()
    if (cleanNama.length < 2 || cleanNama.length > 100) {
        return ValidationResult(valid = false, message = "Nama lengkap wajib diisi (2–100 karakter).")
    }

    val cleanUsername = username.trim()
    if (cleanUsername.length < 3 || cleanUsername.length > 50) {
        return ValidationResult(valid = false, message = "Username wajib diisi (3–50 karakter).")
    }

    if (jabatan.trim().length > 100) {
        return ValidationResult(valid = false, message = "Jabatan maksimal 100 karakter.")
    }
    if (email.trim().length > 120) {
        return ValidationResult(valid = false, message = "Email maksimal 120 karakter.")
    }
    if (noHp.trim().length > 30) {
        return ValidationResult(valid = false, message = "Nomor HP maksimal 30 karakter.")
    }

    return ValidationResult(valid = true)
}

fun validateChangePasswordForm(
    passwordLama: String,
    passwordBaru: String,
    konfirmasiPassword: String
): ValidationResult {
    if (passwordLama.isEmpty()) {
        return ValidationResult(valid = false, message = "Password saat ini wajib diisi.")
    }
    if (passwordBaru.length < 6) {
        return ValidationResult(valid = false, message = "Password baru minimal 6 karakter.")
    }
    if (passwordBaru.length > 100) {
        return ValidationResult(valid = false, message = "Password baru maksimal 100 karakter.")
    }
    if (passwordBaru != konfirmasiPassword) {
        return ValidationResult(valid = false, message = "Konfirmasi password baru tidak cocok.")
    }
    return ValidationResult(valid = true)
}

// ======================================================
// Menu Harian ViewModel
// ======================================================

data class MenuHarianUiState(
    val tanggal: String,
    val todayDate: String,
    val tomorrowDate: String,
    val selectedCategory: String = "semua",
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val quota: DailyQuotaDto? = null,
    val menus: List<CatalogMenuItemDto> = emptyList(),
    val togglingMenuIds: Set<Long> = emptySet(),
    val editingMenu: CatalogMenuItemDto? = null,
    val editNama: String = "",
    val editDeskripsi: String = "",
    val editHarga: String = "",
    val editKategori: String = "paket a",
    val editStok: String = "",
    val editFotoPath: String? = null,
    val editFotoPreviewUrl: String? = null,
    val isUploadingEditFoto: Boolean = false,
    val isSavingEdit: Boolean = false,
    val editErrorMessage: String? = null,
    val deletingMenu: CatalogMenuItemDto? = null,
    val isDeleting: Boolean = false,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
)

class MenuHarianViewModel(
    private val adminRepository: AdminRepository,
    clock: Clock = Clock.system(WartegConstants.JAKARTA_ZONE)
) : ViewModel() {

    private val todayIso = BusinessRules.jakartaToday(clock).toString()
    private val tomorrowIso = BusinessRules.minPickupDate(clock).toString()

    private val _uiState = MutableStateFlow(
        MenuHarianUiState(
            tanggal = tomorrowIso,
            todayDate = todayIso,
            tomorrowDate = tomorrowIso
        )
    )
    val uiState: StateFlow<MenuHarianUiState> = _uiState.asStateFlow()

    init {
        loadMenus()
    }

    fun selectDate(isoDate: String) {
        val clean = isoDate.trim()
        if (clean.isEmpty()) return
        _uiState.update { it.copy(tanggal = clean) }
        loadMenus()
    }

    fun onCategoryFilterChange(category: String) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun loadMenus() {
        val tanggal = _uiState.value.tanggal
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = adminRepository.getAdminMenu(tanggal)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            tanggal = result.data.tanggal.ifBlank { tanggal },
                            quota = result.data.quota,
                            menus = result.data.menus,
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

    fun toggleAvailability(menu: CatalogMenuItemDto, tersedia: Boolean) {
        val tanggal = _uiState.value.tanggal
        if (menu.id in _uiState.value.togglingMenuIds) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    togglingMenuIds = it.togglingMenuIds + menu.id,
                    errorMessage = null
                )
            }
            when (val result = adminRepository.toggleDailyMenu(tanggal, menu.id, tersedia)) {
                is ApiResult.Success -> {
                    val finalAvailable = result.data.tersedia ?: tersedia
                    _uiState.update { state ->
                        state.copy(
                            togglingMenuIds = state.togglingMenuIds - menu.id,
                            menus = state.menus.map { item ->
                                if (item.id == menu.id) {
                                    item.copy(tersediaHariIni = finalAvailable)
                                } else {
                                    item
                                }
                            },
                            feedbackMessage = "${menu.nama} ${if (finalAvailable) "diaktifkan" else "dinonaktifkan"} untuk $tanggal."
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            togglingMenuIds = it.togglingMenuIds - menu.id,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun openEditDialog(menu: CatalogMenuItemDto) {
        _uiState.update {
            it.copy(
                editingMenu = menu,
                editNama = menu.nama,
                editDeskripsi = menu.deskripsi.orEmpty(),
                editHarga = menu.harga.toString(),
                editKategori = menu.kategori.lowercase().takeIf { cat -> cat in MENU_CATEGORIES } ?: "paket a",
                editStok = menu.stokHariIni.toString(),
                editFotoPath = menu.foto?.takeIf { f -> f.isNotBlank() },
                editFotoPreviewUrl = menu.fotoUrl.takeIf { url -> url.isNotBlank() },
                editErrorMessage = null
            )
        }
    }

    fun dismissEditDialog() {
        if (_uiState.value.isSavingEdit || _uiState.value.isUploadingEditFoto) return
        _uiState.update { it.copy(editingMenu = null, editErrorMessage = null) }
    }

    fun onEditNamaChange(value: String) {
        _uiState.update { it.copy(editNama = value, editErrorMessage = null) }
    }

    fun onEditDeskripsiChange(value: String) {
        _uiState.update { it.copy(editDeskripsi = value, editErrorMessage = null) }
    }

    fun onEditHargaChange(value: String) {
        val digits = value.filter { it.isDigit() }
        _uiState.update { it.copy(editHarga = digits, editErrorMessage = null) }
    }

    fun onEditKategoriChange(value: String) {
        _uiState.update { it.copy(editKategori = value, editErrorMessage = null) }
    }

    fun onEditStokChange(value: String) {
        val digits = value.filter { it.isDigit() }
        _uiState.update { it.copy(editStok = digits, editErrorMessage = null) }
    }

    fun uploadEditPhoto(file: File) {
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingEditFoto = true, editErrorMessage = null) }
            when (val result = adminRepository.uploadImage("menu", file)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isUploadingEditFoto = false,
                            editFotoPath = result.data.url ?: it.editFotoPath,
                            editFotoPreviewUrl = result.data.previewUrl ?: result.data.url ?: it.editFotoPreviewUrl,
                            feedbackMessage = "Foto menu siap disimpan."
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isUploadingEditFoto = false,
                            editErrorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun saveEditedMenu() {
        val state = _uiState.value
        val target = state.editingMenu ?: return
        val validation = validateMenuForm(
            nama = state.editNama,
            deskripsi = state.editDeskripsi,
            hargaInput = state.editHarga,
            kategori = state.editKategori,
            stokInput = state.editStok,
            tanggal = state.tanggal
        )
        if (!validation.valid) {
            _uiState.update { it.copy(editErrorMessage = validation.message) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSavingEdit = true, editErrorMessage = null) }
            val request = SaveMenuRequestDto(
                id = target.id,
                nama = state.editNama.trim(),
                deskripsi = state.editDeskripsi.trim(),
                harga = validation.parsedHarga,
                kategori = state.editKategori.trim().lowercase(),
                stok = validation.parsedStok,
                foto = state.editFotoPath,
                tanggal = state.tanggal
            )
            when (val result = adminRepository.saveMenu(request)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSavingEdit = false,
                            editingMenu = null,
                            editErrorMessage = null,
                            feedbackMessage = "Menu ${request.nama} berhasil diperbarui."
                        )
                    }
                    loadMenus()
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSavingEdit = false,
                            editErrorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun requestDeleteMenu(menu: CatalogMenuItemDto) {
        _uiState.update { it.copy(deletingMenu = menu) }
    }

    fun dismissDeleteDialog() {
        if (_uiState.value.isDeleting) return
        _uiState.update { it.copy(deletingMenu = null) }
    }

    fun confirmDeleteMenu() {
        val target = _uiState.value.deletingMenu ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true, errorMessage = null) }
            when (val result = adminRepository.deleteMenu(target.id)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isDeleting = false,
                            deletingMenu = null,
                            feedbackMessage = "Menu ${target.nama} berhasil dinonaktifkan/dihapus."
                        )
                    }
                    loadMenus()
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isDeleting = false,
                            deletingMenu = null,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun showFeedback(message: String) {
        _uiState.update { it.copy(feedbackMessage = message) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}

// ======================================================
// Tambah / Edit Menu ViewModel
// ======================================================

data class TambahMenuUiState(
    val editingMenuId: Long? = null,
    val nama: String = "",
    val deskripsi: String = "",
    val harga: String = "",
    val kategori: String = "paket a",
    val stok: String = "",
    val applyDailyStockDate: Boolean = false,
    val tanggal: String,
    val fotoPath: String? = null,
    val fotoPreviewUrl: String? = null,
    val isUploadingPhoto: Boolean = false,
    val isSaving: Boolean = false,
    val existingMenus: List<CatalogMenuItemDto> = emptyList(),
    val isLoadingExistingMenus: Boolean = false,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null,
    val savedSuccessMessage: String? = null
)

class TambahMenuViewModel(
    private val adminRepository: AdminRepository,
    clock: Clock = Clock.system(WartegConstants.JAKARTA_ZONE)
) : ViewModel() {

    private val defaultTanggal = BusinessRules.minPickupDate(clock).toString()

    private val _uiState = MutableStateFlow(
        TambahMenuUiState(tanggal = defaultTanggal)
    )
    val uiState: StateFlow<TambahMenuUiState> = _uiState.asStateFlow()

    fun onNamaChange(value: String) {
        _uiState.update { it.copy(nama = value, errorMessage = null, savedSuccessMessage = null) }
    }

    fun onDeskripsiChange(value: String) {
        _uiState.update { it.copy(deskripsi = value, errorMessage = null, savedSuccessMessage = null) }
    }

    fun onHargaChange(value: String) {
        val digits = value.filter { it.isDigit() }
        _uiState.update { it.copy(harga = digits, errorMessage = null, savedSuccessMessage = null) }
    }

    fun onKategoriChange(value: String) {
        _uiState.update { it.copy(kategori = value, errorMessage = null, savedSuccessMessage = null) }
    }

    fun onStokChange(value: String) {
        val digits = value.filter { it.isDigit() }
        _uiState.update { it.copy(stok = digits, errorMessage = null, savedSuccessMessage = null) }
    }

    fun onApplyDailyStockDateChange(enabled: Boolean) {
        _uiState.update { it.copy(applyDailyStockDate = enabled, errorMessage = null) }
    }

    fun onTanggalChange(isoDate: String) {
        val clean = isoDate.trim()
        if (clean.isNotEmpty()) {
            _uiState.update { it.copy(tanggal = clean, errorMessage = null) }
        }
    }

    fun uploadPhoto(file: File) {
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingPhoto = true, errorMessage = null) }
            when (val result = adminRepository.uploadImage("menu", file)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isUploadingPhoto = false,
                            fotoPath = result.data.url ?: it.fotoPath,
                            fotoPreviewUrl = result.data.previewUrl ?: result.data.url ?: it.fotoPreviewUrl,
                            feedbackMessage = "Foto menu berhasil diunggah."
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isUploadingPhoto = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun clearPhoto() {
        _uiState.update { it.copy(fotoPath = null, fotoPreviewUrl = null) }
    }

    fun loadExistingMenus() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingExistingMenus = true) }
            when (val result = adminRepository.getAdminMenu(_uiState.value.tanggal)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingExistingMenus = false,
                            existingMenus = result.data.menus
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingExistingMenus = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun selectMenuForEdit(menu: CatalogMenuItemDto) {
        _uiState.update {
            it.copy(
                editingMenuId = menu.id,
                nama = menu.nama,
                deskripsi = menu.deskripsi.orEmpty(),
                harga = menu.harga.toString(),
                kategori = menu.kategori.lowercase().takeIf { cat -> cat in MENU_CATEGORIES } ?: "paket a",
                stok = (menu.stokDefault ?: menu.stokHariIni).toString(),
                fotoPath = menu.foto?.takeIf { f -> f.isNotBlank() },
                fotoPreviewUrl = menu.fotoUrl.takeIf { u -> u.isNotBlank() },
                errorMessage = null,
                savedSuccessMessage = null
            )
        }
    }

    fun resetFormToCreateNew() {
        _uiState.update {
            TambahMenuUiState(
                tanggal = defaultTanggal,
                existingMenus = it.existingMenus
            )
        }
    }

    fun submitMenu() {
        val state = _uiState.value
        val targetTanggal = if (state.applyDailyStockDate) state.tanggal else null
        val validation = validateMenuForm(
            nama = state.nama,
            deskripsi = state.deskripsi,
            hargaInput = state.harga,
            kategori = state.kategori,
            stokInput = state.stok,
            tanggal = targetTanggal
        )
        if (!validation.valid) {
            _uiState.update { it.copy(errorMessage = validation.message) }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSaving = true,
                    errorMessage = null,
                    savedSuccessMessage = null
                )
            }
            val wasEditing = state.editingMenuId != null
            val request = SaveMenuRequestDto(
                id = state.editingMenuId,
                nama = state.nama.trim(),
                deskripsi = state.deskripsi.trim(),
                harga = validation.parsedHarga,
                kategori = state.kategori.trim().lowercase(),
                stok = validation.parsedStok,
                foto = state.fotoPath,
                tanggal = targetTanggal
            )
            when (val result = adminRepository.saveMenu(request)) {
                is ApiResult.Success -> {
                    val msg = if (wasEditing) {
                        "Perubahan menu ${request.nama} berhasil disimpan."
                    } else {
                        "Menu baru ${request.nama} berhasil ditambahkan."
                    }
                    _uiState.update {
                        TambahMenuUiState(
                            tanggal = defaultTanggal,
                            existingMenus = it.existingMenus,
                            feedbackMessage = msg,
                            savedSuccessMessage = msg
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun showFeedback(message: String) {
        _uiState.update { it.copy(feedbackMessage = message) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}

// ======================================================
// Pengaturan QRIS (Owner Only) ViewModel
// ======================================================

data class QrisSettingsUiState(
    val isSessionHydrated: Boolean = false,
    val sessionAdmin: AdminUserDto? = null,
    val isLoading: Boolean = false,
    val configLoaded: Boolean = false,
    val namaMerchant: String = "",
    val nmid: String = "",
    val instruksi: String = "",
    val batasBayarJam: String = "24",
    val qrisGambarPath: String = "",
    val qrisPreviewUrl: String = "",
    val isUploadingQris: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
)

class QrisSettingsViewModel(
    private val adminRepository: AdminRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(QrisSettingsUiState())
    val uiState: StateFlow<QrisSettingsUiState> = _uiState.asStateFlow()

    private var initialFetchDone = false

    init {
        viewModelScope.launch {
            adminRepository.adminSessionFlow.collect { session ->
                val admin = session?.admin
                _uiState.update {
                    it.copy(
                        isSessionHydrated = true,
                        sessionAdmin = admin
                    )
                }
                if (isOwnerAdmin(admin)) {
                    if (!initialFetchDone) {
                        initialFetchDone = true
                        loadConfig()
                    }
                } else {
                    initialFetchDone = false
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            configLoaded = false
                        )
                    }
                }
            }
        }
    }

    fun loadConfig() {
        if (!isOwnerAdmin(_uiState.value.sessionAdmin)) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = "Akses Khusus Owner."
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = adminRepository.getQrisConfig()) {
                is ApiResult.Success -> {
                    applyConfig(result.data)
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

    private fun applyConfig(config: StoreConfigDto) {
        _uiState.update {
            it.copy(
                isLoading = false,
                configLoaded = true,
                namaMerchant = config.qrisNamaMerchant,
                nmid = config.qrisNmid,
                instruksi = config.qrisInstruksi,
                batasBayarJam = config.batasBayarJam.toString(),
                qrisGambarPath = config.qrisGambar,
                qrisPreviewUrl = config.qrisGambarUrl.ifBlank { config.qrisGambar },
                errorMessage = null
            )
        }
    }

    fun onNamaMerchantChange(value: String) {
        _uiState.update { it.copy(namaMerchant = value, errorMessage = null) }
    }

    fun onNmidChange(value: String) {
        _uiState.update { it.copy(nmid = value, errorMessage = null) }
    }

    fun onInstruksiChange(value: String) {
        _uiState.update { it.copy(instruksi = value, errorMessage = null) }
    }

    fun onBatasBayarJamChange(value: String) {
        val digits = value.filter { it.isDigit() }
        _uiState.update { it.copy(batasBayarJam = digits, errorMessage = null) }
    }

    fun uploadQrisImage(file: File) {
        if (!isOwnerAdmin(_uiState.value.sessionAdmin)) {
            _uiState.update { it.copy(errorMessage = "Akses Khusus Owner.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingQris = true, errorMessage = null) }
            when (val result = adminRepository.uploadImage("qris", file)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isUploadingQris = false,
                            qrisGambarPath = result.data.url ?: it.qrisGambarPath,
                            qrisPreviewUrl = result.data.previewUrl ?: result.data.url ?: it.qrisPreviewUrl,
                            feedbackMessage = "Gambar QRIS baru siap disimpan."
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isUploadingQris = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun saveConfig() {
        val state = _uiState.value
        if (!isOwnerAdmin(state.sessionAdmin)) {
            _uiState.update { it.copy(errorMessage = "Akses Khusus Owner.") }
            return
        }
        val validation = validateQrisConfigForm(
            namaMerchant = state.namaMerchant,
            nmid = state.nmid,
            instruksi = state.instruksi,
            batasBayarJamInput = state.batasBayarJam
        )
        if (!validation.valid) {
            _uiState.update { it.copy(errorMessage = validation.message) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            val request = SaveQrisRequestDto(
                qrisNamaMerchant = state.namaMerchant.trim(),
                qrisNmid = state.nmid.trim(),
                qrisInstruksi = state.instruksi.trim(),
                batasBayarJam = validation.parsedBatasJam,
                qrisGambar = state.qrisGambarPath.takeIf { it.isNotBlank() }
            )
            when (val result = adminRepository.saveQrisConfig(request)) {
                is ApiResult.Success -> {
                    applyConfig(result.data)
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            feedbackMessage = "Pengaturan QRIS berhasil diperbarui."
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun showFeedback(message: String) {
        _uiState.update { it.copy(feedbackMessage = message) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}

// ======================================================
// Kelola Akun (Owner Only) ViewModel
// ======================================================

data class AkunUiState(
    val isSessionHydrated: Boolean = false,
    val sessionAdmin: AdminUserDto? = null,
    val isLoading: Boolean = false,
    val accounts: List<AdminUserDto> = emptyList(),
    val newUsername: String = "",
    val newNama: String = "",
    val newPassword: String = "",
    val newRole: String = "admin",
    val isCreating: Boolean = false,
    val formErrorMessage: String? = null,
    val deletingAccount: AdminUserDto? = null,
    val isDeleting: Boolean = false,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
)

class AkunViewModel(
    private val adminRepository: AdminRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AkunUiState())
    val uiState: StateFlow<AkunUiState> = _uiState.asStateFlow()

    private var initialFetchDone = false

    init {
        viewModelScope.launch {
            adminRepository.adminSessionFlow.collect { session ->
                val admin = session?.admin
                _uiState.update {
                    it.copy(
                        isSessionHydrated = true,
                        sessionAdmin = admin
                    )
                }
                if (isOwnerAdmin(admin)) {
                    if (!initialFetchDone) {
                        initialFetchDone = true
                        loadAccounts()
                    }
                } else {
                    initialFetchDone = false
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            accounts = emptyList()
                        )
                    }
                }
            }
        }
    }

    fun loadAccounts() {
        if (!isOwnerAdmin(_uiState.value.sessionAdmin)) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = "Akses Khusus Owner."
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = adminRepository.getAccounts()) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            accounts = result.data,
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

    fun onNewUsernameChange(value: String) {
        _uiState.update { it.copy(newUsername = value, formErrorMessage = null) }
    }

    fun onNewNamaChange(value: String) {
        _uiState.update { it.copy(newNama = value, formErrorMessage = null) }
    }

    fun onNewPasswordChange(value: String) {
        _uiState.update { it.copy(newPassword = value, formErrorMessage = null) }
    }

    fun onNewRoleChange(value: String) {
        _uiState.update { it.copy(newRole = value, formErrorMessage = null) }
    }

    fun createAccount() {
        val state = _uiState.value
        if (!isOwnerAdmin(state.sessionAdmin)) {
            _uiState.update { it.copy(formErrorMessage = "Akses Khusus Owner.") }
            return
        }
        val validation = validateCreateAccountForm(
            username = state.newUsername,
            nama = state.newNama,
            password = state.newPassword,
            role = state.newRole
        )
        if (!validation.valid) {
            _uiState.update { it.copy(formErrorMessage = validation.message) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isCreating = true, formErrorMessage = null) }
            val request = CreateAccountRequestDto(
                username = state.newUsername.trim(),
                nama = state.newNama.trim(),
                password = state.newPassword,
                role = state.newRole.trim().lowercase()
            )
            when (val result = adminRepository.createAccount(request)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isCreating = false,
                            newUsername = "",
                            newNama = "",
                            newPassword = "",
                            newRole = "admin",
                            formErrorMessage = null,
                            feedbackMessage = "Akun @${request.username} berhasil ditambahkan."
                        )
                    }
                    loadAccounts()
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isCreating = false,
                            formErrorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun requestDeleteAccount(account: AdminUserDto) {
        val check = canDeleteAccount(account.id, _uiState.value.sessionAdmin?.id)
        if (!check.valid) {
            _uiState.update { it.copy(feedbackMessage = check.message) }
            return
        }
        _uiState.update { it.copy(deletingAccount = account) }
    }

    fun dismissDeleteDialog() {
        if (_uiState.value.isDeleting) return
        _uiState.update { it.copy(deletingAccount = null) }
    }

    fun confirmDeleteAccount() {
        val state = _uiState.value
        if (!isOwnerAdmin(state.sessionAdmin)) {
            _uiState.update { it.copy(deletingAccount = null, errorMessage = "Akses Khusus Owner.") }
            return
        }
        val target = state.deletingAccount ?: return
        val check = canDeleteAccount(target.id, state.sessionAdmin?.id)
        if (!check.valid) {
            _uiState.update { it.copy(deletingAccount = null, errorMessage = check.message) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true, errorMessage = null) }
            when (val result = adminRepository.deleteAccount(target.id)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isDeleting = false,
                            deletingAccount = null,
                            feedbackMessage = "Akun @${target.username} berhasil dihapus."
                        )
                    }
                    loadAccounts()
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isDeleting = false,
                            deletingAccount = null,
                            errorMessage = result.message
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

// ======================================================
// Profil Saya ViewModel
// ======================================================

data class ProfilUiState(
    val currentAdmin: AdminUserDto? = null,
    val isLoading: Boolean = true,
    val nama: String = "",
    val username: String = "",
    val jabatan: String = "",
    val email: String = "",
    val noHp: String = "",
    val fotoPath: String? = null,
    val fotoPreviewUrl: String? = null,
    val isUploadingAvatar: Boolean = false,
    val isSavingProfile: Boolean = false,
    val profileErrorMessage: String? = null,
    val passwordLama: String = "",
    val passwordBaru: String = "",
    val konfirmasiPassword: String = "",
    val isChangingPassword: Boolean = false,
    val passwordErrorMessage: String? = null,
    val feedbackMessage: String? = null
)

class ProfilViewModel(
    private val adminRepository: AdminRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfilUiState())
    val uiState: StateFlow<ProfilUiState> = _uiState.asStateFlow()

    private var hasInitializedForm = false

    init {
        viewModelScope.launch {
            adminRepository.adminSessionFlow.collect { session ->
                val admin = session?.admin
                _uiState.update { state ->
                    if (!hasInitializedForm && admin != null) {
                        hasInitializedForm = true
                        state.copy(
                            currentAdmin = admin,
                            isLoading = false,
                            nama = admin.nama,
                            username = admin.username,
                            jabatan = admin.jabatan,
                            email = admin.email,
                            noHp = admin.noHp,
                            fotoPath = admin.foto.takeIf { it.isNotBlank() },
                            fotoPreviewUrl = admin.fotoUrl?.takeIf { it.isNotBlank() }
                        )
                    } else {
                        state.copy(
                            currentAdmin = admin,
                            isLoading = false
                        )
                    }
                }
            }
        }
        refreshProfile()
    }

    fun refreshProfile() {
        if (adminRepository.currentAdminToken().isNullOrBlank()) {
            _uiState.update { it.copy(isLoading = false) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, profileErrorMessage = null) }
            when (val result = adminRepository.refreshCurrentAdmin()) {
                is ApiResult.Success -> {
                    val admin = result.data
                    hasInitializedForm = true
                    _uiState.update {
                        it.copy(
                            currentAdmin = admin,
                            isLoading = false,
                            nama = admin.nama,
                            username = admin.username,
                            jabatan = admin.jabatan,
                            email = admin.email,
                            noHp = admin.noHp,
                            fotoPath = admin.foto.takeIf { f -> f.isNotBlank() },
                            fotoPreviewUrl = admin.fotoUrl?.takeIf { u -> u.isNotBlank() },
                            profileErrorMessage = null
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            profileErrorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun onNamaChange(value: String) {
        _uiState.update { it.copy(nama = value, profileErrorMessage = null) }
    }

    fun onUsernameChange(value: String) {
        _uiState.update { it.copy(username = value, profileErrorMessage = null) }
    }

    fun onJabatanChange(value: String) {
        _uiState.update { it.copy(jabatan = value, profileErrorMessage = null) }
    }

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, profileErrorMessage = null) }
    }

    fun onNoHpChange(value: String) {
        _uiState.update { it.copy(noHp = value, profileErrorMessage = null) }
    }

    fun uploadAvatar(file: File) {
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingAvatar = true, profileErrorMessage = null) }
            when (val result = adminRepository.uploadImage("avatar", file)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isUploadingAvatar = false,
                            fotoPath = result.data.url ?: it.fotoPath,
                            fotoPreviewUrl = result.data.previewUrl ?: result.data.url ?: it.fotoPreviewUrl,
                            feedbackMessage = "Foto profil baru siap disimpan."
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isUploadingAvatar = false,
                            profileErrorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun saveProfile() {
        val state = _uiState.value
        val validation = validateProfileForm(
            nama = state.nama,
            username = state.username,
            jabatan = state.jabatan,
            email = state.email,
            noHp = state.noHp
        )
        if (!validation.valid) {
            _uiState.update { it.copy(profileErrorMessage = validation.message) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSavingProfile = true, profileErrorMessage = null) }
            val request = UpdateProfileRequestDto(
                nama = state.nama.trim(),
                username = state.username.trim(),
                jabatan = state.jabatan.trim(),
                email = state.email.trim(),
                noHp = state.noHp.trim(),
                foto = state.fotoPath
            )
            when (val result = adminRepository.updateProfile(request)) {
                is ApiResult.Success -> {
                    val updated = result.data
                    _uiState.update {
                        it.copy(
                            isSavingProfile = false,
                            currentAdmin = updated,
                            nama = updated.nama,
                            username = updated.username,
                            jabatan = updated.jabatan,
                            email = updated.email,
                            noHp = updated.noHp,
                            fotoPath = updated.foto.takeIf { f -> f.isNotBlank() } ?: it.fotoPath,
                            fotoPreviewUrl = updated.fotoUrl?.takeIf { u -> u.isNotBlank() } ?: it.fotoPreviewUrl,
                            profileErrorMessage = null,
                            feedbackMessage = "Profil akun berhasil diperbarui."
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSavingProfile = false,
                            profileErrorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun onPasswordLamaChange(value: String) {
        _uiState.update { it.copy(passwordLama = value, passwordErrorMessage = null) }
    }

    fun onPasswordBaruChange(value: String) {
        _uiState.update { it.copy(passwordBaru = value, passwordErrorMessage = null) }
    }

    fun onKonfirmasiPasswordChange(value: String) {
        _uiState.update { it.copy(konfirmasiPassword = value, passwordErrorMessage = null) }
    }

    fun changePassword() {
        val state = _uiState.value
        val validation = validateChangePasswordForm(
            passwordLama = state.passwordLama,
            passwordBaru = state.passwordBaru,
            konfirmasiPassword = state.konfirmasiPassword
        )
        if (!validation.valid) {
            _uiState.update { it.copy(passwordErrorMessage = validation.message) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isChangingPassword = true, passwordErrorMessage = null) }
            when (val result = adminRepository.changePassword(state.passwordLama, state.passwordBaru)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isChangingPassword = false,
                            passwordLama = "",
                            passwordBaru = "",
                            konfirmasiPassword = "",
                            passwordErrorMessage = null,
                            feedbackMessage = result.data
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isChangingPassword = false,
                            passwordErrorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun showFeedback(message: String) {
        _uiState.update { it.copy(feedbackMessage = message) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}

class AdminManageViewModelFactory(
    private val adminRepository: AdminRepository,
    private val clock: Clock = Clock.system(WartegConstants.JAKARTA_ZONE)
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(MenuHarianViewModel::class.java) ->
                MenuHarianViewModel(adminRepository, clock) as T
            modelClass.isAssignableFrom(TambahMenuViewModel::class.java) ->
                TambahMenuViewModel(adminRepository, clock) as T
            modelClass.isAssignableFrom(QrisSettingsViewModel::class.java) ->
                QrisSettingsViewModel(adminRepository) as T
            modelClass.isAssignableFrom(AkunViewModel::class.java) ->
                AkunViewModel(adminRepository) as T
            modelClass.isAssignableFrom(ProfilViewModel::class.java) ->
                ProfilViewModel(adminRepository) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
