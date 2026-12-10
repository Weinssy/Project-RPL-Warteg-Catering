package com.wartegpaksanam.app.feature.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.wartegpaksanam.app.core.designsystem.EmptyStateView
import com.wartegpaksanam.app.core.designsystem.LoadingView
import com.wartegpaksanam.app.core.designsystem.NoticeBanner
import com.wartegpaksanam.app.core.designsystem.StatusBadge
import com.wartegpaksanam.app.core.designsystem.WartegCard
import com.wartegpaksanam.app.core.designsystem.WartegColors
import com.wartegpaksanam.app.core.designsystem.WartegDimens
import com.wartegpaksanam.app.core.designsystem.WartegPrimaryButton
import com.wartegpaksanam.app.core.designsystem.WartegSecondaryButton
import com.wartegpaksanam.app.core.designsystem.WartegTone
import com.wartegpaksanam.app.core.util.Formatters
import com.wartegpaksanam.app.core.util.MediaHelper
import com.wartegpaksanam.app.core.util.WartegConstants
import com.wartegpaksanam.app.data.model.AdminUserDto
import com.wartegpaksanam.app.data.model.CatalogMenuItemDto
import com.wartegpaksanam.app.navigation.WartegRoutes
import kotlinx.coroutines.launch
import java.io.File

internal data class MediaUploadCallbacks(
    val isPreparing: Boolean,
    val launchCamera: () -> Unit,
    val launchGallery: () -> Unit
)

@Composable
internal fun rememberImageUploadCallbacks(
    isBusy: Boolean,
    onFileReady: (File) -> Unit,
    onError: (String) -> Unit
): MediaUploadCallbacks {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnFileReady by rememberUpdatedState(onFileReady)
    val currentOnError by rememberUpdatedState(onError)

    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var isPreparing by remember { mutableStateOf(false) }

    fun processUri(uri: Uri) {
        scope.launch {
            isPreparing = true
            try {
                val prepared = MediaHelper.prepareUploadImage(context, uri)
                prepared.onSuccess { file ->
                    currentOnFileReady(file)
                }.onFailure { err ->
                    currentOnError(err.message ?: "Gagal memproses gambar yang dipilih.")
                }
            } finally {
                isPreparing = false
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uriStr = pendingCameraUriString
        pendingCameraUriString = null
        if (success && !uriStr.isNullOrBlank()) {
            processUri(Uri.parse(uriStr))
        }
    }

    val pickMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            processUri(uri)
        }
    }

    return MediaUploadCallbacks(
        isPreparing = isPreparing,
        launchCamera = {
            if (!isBusy && !isPreparing) {
                runCatching {
                    val cameraUri = MediaHelper.createTempCameraUri(context)
                    pendingCameraUriString = cameraUri.toString()
                    takePictureLauncher.launch(cameraUri)
                }.onFailure { err ->
                    pendingCameraUriString = null
                    currentOnError(err.message ?: "Kamera tidak tersedia di perangkat ini.")
                }
            }
        },
        launchGallery = {
            if (!isBusy && !isPreparing) {
                runCatching {
                    pickMediaLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }.onFailure { err ->
                    currentOnError(err.message ?: "Galeri tidak dapat dibuka.")
                }
            }
        }
    )
}

@Composable
internal fun ImageSourceButtonsRow(
    isUploading: Boolean,
    isPreparing: Boolean,
    onCaptureCamera: () -> Unit,
    onPickGallery: () -> Unit,
    modifier: Modifier = Modifier
) {
    val busy = isUploading || isPreparing
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        WartegSecondaryButton(
            text = if (busy) "Proses..." else "Kamera",
            onClick = onCaptureCamera,
            enabled = !busy,
            loading = busy,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.CameraAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            modifier = Modifier.weight(1f)
        )
        WartegSecondaryButton(
            text = "Galeri",
            onClick = onPickGallery,
            enabled = !busy,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun MenuCategoryChipRow(
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    includeAllOption: Boolean = false,
    modifier: Modifier = Modifier
) {
    val options = remember(includeAllOption) {
        buildList {
            if (includeAllOption) add("semua")
            addAll(MENU_CATEGORIES)
        }
    }
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(options, key = { it }) { cat ->
            val selected = selectedCategory.equals(cat, ignoreCase = true)
            FilterChip(
                selected = selected,
                onClick = { onSelectCategory(cat) },
                label = {
                    Text(
                        text = if (cat == "semua") "Semua" else menuCategoryLabel(cat),
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = WartegColors.TerracottaAccent,
                    selectedLabelColor = androidx.compose.ui.graphics.Color.White,
                    containerColor = WartegColors.PaperCard,
                    labelColor = WartegColors.EspressoInk
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = WartegColors.RuleBorder,
                    selectedBorderColor = WartegColors.TerracottaAccent
                ),
                modifier = Modifier.defaultMinSize(minHeight = WartegDimens.MinTouchTarget)
            )
        }
    }
}

@Composable
internal fun OwnerAccessGate(
    accessState: OwnerAccessState,
    onBackToDashboard: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    when (accessState) {
        OwnerAccessState.LOADING -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                LoadingView(message = "Memeriksa hak akses Owner...")
            }
        }
        OwnerAccessState.DENIED -> {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NoticeBanner(
                    tone = WartegTone.BAD,
                    title = "Akses Khusus Owner",
                    message = "Halaman ini hanya dapat diakses oleh akun dengan peran Owner."
                )
                WartegPrimaryButton(
                    text = "Kembali ke Dashboard",
                    onClick = onBackToDashboard,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        OwnerAccessState.GRANTED -> {
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TambahMenuScreen(
    viewModel: TambahMenuViewModel,
    currentAdmin: AdminUserDto?,
    isLoggingOut: Boolean,
    onNavigateRoute: (String) -> Unit,
    onBackToCustomer: () -> Unit,
    onLogout: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showEditPickerSheet by rememberSaveable { mutableStateOf(false) }

    val mediaCallbacks = rememberImageUploadCallbacks(
        isBusy = state.isUploadingPhoto || state.isSaving,
        onFileReady = viewModel::uploadPhoto,
        onError = viewModel::showFeedback
    )

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val isEditing = state.editingMenuId != null

    AdminShellScaffold(
        title = if (isEditing) "Edit Menu" else "Tambah Menu",
        subtitle = "Tambah atau perbarui menu katering & POS",
        currentRoute = WartegRoutes.ADMIN_TAMBAH_MENU,
        currentAdmin = currentAdmin,
        isLoggingOut = isLoggingOut,
        snackbarHostState = snackbarHostState,
        onNavigateRoute = onNavigateRoute,
        onBackToCustomer = onBackToCustomer,
        onLogout = onLogout,
        trailingAction = {
            TextButton(
                onClick = {
                    viewModel.loadExistingMenus()
                    showEditPickerSheet = true
                },
                modifier = Modifier.defaultMinSize(minHeight = WartegDimens.MinTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = null,
                    tint = WartegColors.TerracottaAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.size(4.dp))
                Text(
                    text = "Pilih Menu",
                    color = WartegColors.TerracottaAccent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                WartegCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = WartegColors.SandSurface
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            StatusBadge(
                                label = if (isEditing) "Mode Edit Menu #${state.editingMenuId}" else "Menu Baru",
                                tone = if (isEditing) WartegTone.WARN else WartegTone.OK
                            )
                            Text(
                                text = if (isEditing) {
                                    "Menyunting data menu yang sudah ada."
                                } else {
                                    "Lengkapi detail menu untuk katering dan Kasir POS."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = WartegColors.InkSoft
                            )
                        }
                        if (isEditing) {
                            TextButton(
                                onClick = viewModel::resetFormToCreateNew,
                                modifier = Modifier.defaultMinSize(minHeight = WartegDimens.MinTouchTarget)
                            ) {
                                Text(
                                    text = "Mode Baru",
                                    color = WartegColors.TerracottaAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            if (!state.savedSuccessMessage.isNullOrBlank()) {
                item {
                    NoticeBanner(
                        tone = WartegTone.OK,
                        title = "Berhasil Disimpan",
                        message = state.savedSuccessMessage.orEmpty()
                    )
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                item {
                    NoticeBanner(
                        tone = WartegTone.BAD,
                        message = state.errorMessage.orEmpty()
                    )
                }
            }

            item {
                WartegCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Foto Menu (Opsional)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = WartegColors.EspressoInk
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(WartegDimens.ControlRadius))
                                .background(WartegColors.CreamBackground),
                            contentAlignment = Alignment.Center
                        ) {
                            val preview = state.fotoPreviewUrl
                            if (!preview.isNullOrBlank()) {
                                AsyncImage(
                                    model = preview,
                                    contentDescription = "Pratinjau foto menu",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.RestaurantMenu,
                                        contentDescription = null,
                                        tint = WartegColors.EdgeMuted,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = "Belum ada foto menu",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WartegColors.InkSoft
                                    )
                                }
                            }
                        }

                        ImageSourceButtonsRow(
                            isUploading = state.isUploadingPhoto,
                            isPreparing = mediaCallbacks.isPreparing,
                            onCaptureCamera = mediaCallbacks.launchCamera,
                            onPickGallery = mediaCallbacks.launchGallery
                        )

                        if (!state.fotoPreviewUrl.isNullOrBlank()) {
                            TextButton(
                                onClick = viewModel::clearPhoto,
                                enabled = !state.isUploadingPhoto && !state.isSaving,
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .defaultMinSize(minHeight = WartegDimens.MinTouchTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = null,
                                    tint = WartegColors.BadRed,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Hapus Foto", color = WartegColors.BadRed)
                            }
                        }
                    }
                }
            }

            item {
                WartegCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Informasi Menu",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = WartegColors.EspressoInk
                        )

                        OutlinedTextField(
                            value = state.nama,
                            onValueChange = viewModel::onNamaChange,
                            label = { Text("Nama Menu *") },
                            placeholder = { Text("Contoh: Paket Nasi Ayam Bakar") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            colors = wartegOutlinedFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Kategori *",
                                style = MaterialTheme.typography.labelLarge,
                                color = WartegColors.InkSoft
                            )
                            MenuCategoryChipRow(
                                selectedCategory = state.kategori,
                                onSelectCategory = viewModel::onKategoriChange
                            )
                        }

                        OutlinedTextField(
                            value = state.harga,
                            onValueChange = viewModel::onHargaChange,
                            label = { Text("Harga Satuan (Rp) *") },
                            placeholder = { Text("Contoh: 25000") },
                            prefix = { Text("Rp ") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            colors = wartegOutlinedFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = state.stok,
                            onValueChange = viewModel::onStokChange,
                            label = { Text("Stok Awal / Harian (Opsional, 0–${WartegConstants.STOK_MAKS})") },
                            placeholder = { Text("Kosongkan untuk pakai default") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            colors = wartegOutlinedFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = state.deskripsi,
                            onValueChange = viewModel::onDeskripsiChange,
                            label = { Text("Deskripsi Menu (Opsional)") },
                            placeholder = { Text("Isian lauk, sambal, atau keterangan porsi...") },
                            minLines = 2,
                            maxLines = 4,
                            colors = wartegOutlinedFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(WartegDimens.ControlRadius),
                            color = WartegColors.CreamBackground,
                            border = BorderStroke(1.dp, WartegColors.RuleBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Terapkan Stok pada Tanggal Tertentu",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = WartegColors.EspressoInk
                                        )
                                        Text(
                                            text = "Opsional: set stok harian untuk tanggal pilihan.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = WartegColors.InkSoft
                                        )
                                    }
                                    Switch(
                                        checked = state.applyDailyStockDate,
                                        onCheckedChange = viewModel::onApplyDailyStockDateChange,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = androidx.compose.ui.graphics.Color.White,
                                            checkedTrackColor = WartegColors.TerracottaAccent
                                        )
                                    )
                                }

                                if (state.applyDailyStockDate) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = Formatters.formatTanggalIndo(state.tanggal),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = WartegColors.EspressoInk,
                                            modifier = Modifier.weight(1f)
                                        )
                                        WartegSecondaryButton(
                                            text = "Pilih Tanggal",
                                            onClick = { showDatePicker = true },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Outlined.CalendarMonth,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        WartegPrimaryButton(
                            text = if (isEditing) "Simpan Perubahan Menu" else "Simpan Menu Baru",
                            onClick = viewModel::submitMenu,
                            enabled = !state.isUploadingPhoto && !mediaCallbacks.isPreparing,
                            loading = state.isSaving,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.AddBox,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        WartegSecondaryButton(
                            text = "Lihat Daftar Menu Harian",
                            onClick = { onNavigateRoute(WartegRoutes.ADMIN_MENU_HARIAN) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        AdminDatePickerDialog(
            initialIsoDate = state.tanggal,
            onDateSelected = viewModel::onTanggalChange,
            onDismiss = { showDatePicker = false }
        )
    }

    if (showEditPickerSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showEditPickerSheet = false },
            sheetState = sheetState,
            containerColor = WartegColors.PaperCard,
            contentColor = WartegColors.EspressoInk
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Pilih Menu untuk Diedit",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = WartegColors.EspressoInk
                )
                if (state.isLoadingExistingMenus) {
                    LoadingView(message = "Memuat daftar menu...")
                } else if (state.existingMenus.isEmpty()) {
                    EmptyStateView(message = "Belum ada menu terdaftar.")
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.existingMenus, key = { it.id }) { item ->
                            WartegCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    viewModel.selectMenuForEdit(item)
                                    showEditPickerSheet = false
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.nama,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                            color = WartegColors.EspressoInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${menuCategoryLabel(item.kategori)} • ${Formatters.formatRupiah(item.harga)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = WartegColors.InkSoft
                                        )
                                    }
                                    StatusBadge(
                                        label = if (item.aktif) "Aktif" else "Nonaktif",
                                        tone = if (item.aktif) WartegTone.OK else WartegTone.NEUTRAL
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
