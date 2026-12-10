package com.wartegpaksanam.app.feature.admin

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.wartegpaksanam.app.core.designsystem.DashedDivider
import com.wartegpaksanam.app.core.designsystem.EmptyStateView
import com.wartegpaksanam.app.core.designsystem.LeaderLine
import com.wartegpaksanam.app.core.designsystem.LoadingView
import com.wartegpaksanam.app.core.designsystem.NoticeBanner
import com.wartegpaksanam.app.core.designsystem.StatusBadge
import com.wartegpaksanam.app.core.designsystem.WartegCard
import com.wartegpaksanam.app.core.designsystem.WartegColors
import com.wartegpaksanam.app.core.designsystem.WartegDangerButton
import com.wartegpaksanam.app.core.designsystem.WartegDimens
import com.wartegpaksanam.app.core.designsystem.WartegPrimaryButton
import com.wartegpaksanam.app.core.designsystem.WartegSecondaryButton
import com.wartegpaksanam.app.core.designsystem.WartegTone
import com.wartegpaksanam.app.core.util.Formatters
import com.wartegpaksanam.app.core.util.WartegConstants
import com.wartegpaksanam.app.data.model.AdminUserDto
import com.wartegpaksanam.app.data.model.CatalogMenuItemDto
import com.wartegpaksanam.app.data.model.DailyQuotaDto
import com.wartegpaksanam.app.navigation.WartegRoutes

@Composable
fun MenuHarianScreen(
    viewModel: MenuHarianViewModel,
    currentAdmin: AdminUserDto?,
    isLoggingOut: Boolean,
    onNavigateRoute: (String) -> Unit,
    onBackToCustomer: () -> Unit,
    onLogout: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val filteredMenus = remember(state.menus, state.selectedCategory, state.searchQuery) {
        val q = state.searchQuery.trim()
        state.menus.filter { item ->
            val catMatch = state.selectedCategory == "semua" ||
                item.kategori.equals(state.selectedCategory, ignoreCase = true)
            val queryMatch = q.isEmpty() ||
                item.nama.contains(q, ignoreCase = true) ||
                item.deskripsi.orEmpty().contains(q, ignoreCase = true)
            catMatch && queryMatch
        }
    }

    AdminShellScaffold(
        title = "Menu Harian & Stok",
        subtitle = "Atur ketersediaan, stok, dan edit menu",
        currentRoute = WartegRoutes.ADMIN_MENU_HARIAN,
        currentAdmin = currentAdmin,
        isLoggingOut = isLoggingOut,
        snackbarHostState = snackbarHostState,
        onNavigateRoute = onNavigateRoute,
        onBackToCustomer = onBackToCustomer,
        onLogout = onLogout,
        trailingAction = {
            IconButton(
                onClick = viewModel::loadMenus,
                enabled = !state.isLoading,
                modifier = Modifier.size(WartegDimens.MinTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Muat ulang menu harian",
                    tint = WartegColors.EspressoInk
                )
            }
        }
    ) { innerPadding ->
        if (state.isLoading && state.menus.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                LoadingView(message = "Memuat daftar menu harian...")
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    WartegCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Tanggal Pengambilan Menu",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = WartegColors.InkSoft
                                    )
                                    Text(
                                        text = Formatters.formatTanggalIndo(state.tanggal),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = WartegColors.EspressoInk,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                WartegSecondaryButton(
                                    text = "Pilih",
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

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                QuickDateChip(
                                    label = "Hari Ini",
                                    selected = state.tanggal == state.todayDate,
                                    onClick = { viewModel.selectDate(state.todayDate) }
                                )
                                QuickDateChip(
                                    label = "Besok (H-1)",
                                    selected = state.tanggal == state.tomorrowDate,
                                    onClick = { viewModel.selectDate(state.tomorrowDate) }
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                WartegPrimaryButton(
                                    text = "Tambah",
                                    onClick = { onNavigateRoute(WartegRoutes.ADMIN_TAMBAH_MENU) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.AddBox,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                state.quota?.let { quota ->
                    item {
                        DailyQuotaSummaryCard(quota = quota)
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
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::onSearchQueryChange,
                        label = { Text("Cari nama menu") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = WartegColors.InkSoft
                            )
                        },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Bersihkan pencarian",
                                        tint = WartegColors.InkSoft
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        colors = wartegOutlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    MenuCategoryChipRow(
                        selectedCategory = state.selectedCategory,
                        onSelectCategory = viewModel::onCategoryFilterChange,
                        includeAllOption = true
                    )
                }

                if (filteredMenus.isEmpty()) {
                    item {
                        EmptyStateView(
                            message = if (state.menus.isEmpty()) {
                                "Belum ada menu terdaftar untuk tanggal ini."
                            } else {
                                "Tidak ada menu yang cocok dengan filter."
                            },
                            actionLabel = if (state.menus.isEmpty()) "Tambah Menu" else "Reset Filter",
                            onAction = {
                                if (state.menus.isEmpty()) {
                                    onNavigateRoute(WartegRoutes.ADMIN_TAMBAH_MENU)
                                } else {
                                    viewModel.onCategoryFilterChange("semua")
                                    viewModel.onSearchQueryChange("")
                                }
                            }
                        )
                    }
                } else {
                    items(filteredMenus, key = { it.id }) { menu ->
                        AdminMenuManagementCard(
                            menu = menu,
                            isToggling = menu.id in state.togglingMenuIds,
                            onToggleAvailable = { checked ->
                                viewModel.toggleAvailability(menu, checked)
                            },
                            onEditClick = { viewModel.openEditDialog(menu) },
                            onDeleteClick = { viewModel.requestDeleteMenu(menu) }
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        AdminDatePickerDialog(
            initialIsoDate = state.tanggal,
            onDateSelected = viewModel::selectDate,
            onDismiss = { showDatePicker = false }
        )
    }

    if (state.editingMenu != null) {
        EditMenuDialog(
            state = state,
            onNamaChange = viewModel::onEditNamaChange,
            onDeskripsiChange = viewModel::onEditDeskripsiChange,
            onHargaChange = viewModel::onEditHargaChange,
            onKategoriChange = viewModel::onEditKategoriChange,
            onStokChange = viewModel::onEditStokChange,
            onUploadPhoto = viewModel::uploadEditPhoto,
            onPhotoError = viewModel::showFeedback,
            onSave = viewModel::saveEditedMenu,
            onDismiss = viewModel::dismissEditDialog
        )
    }

    state.deletingMenu?.let { menu ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteDialog,
            containerColor = WartegColors.PaperCard,
            title = {
                Text(
                    text = "Nonaktifkan / Hapus Menu?",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = WartegColors.EspressoInk
                )
            },
            text = {
                Text(
                    text = "Menu \"${menu.nama}\" akan dihapus atau dinonaktifkan dari daftar menu.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WartegColors.InkSoft
                )
            },
            confirmButton = {
                WartegDangerButton(
                    text = "Hapus",
                    onClick = viewModel::confirmDeleteMenu,
                    loading = state.isDeleting
                )
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissDeleteDialog,
                    enabled = !state.isDeleting,
                    modifier = Modifier.defaultMinSize(minHeight = WartegDimens.MinTouchTarget)
                ) {
                    Text("Batal", color = WartegColors.InkSoft)
                }
            }
        )
    }
}

@Composable
private fun QuickDateChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = WartegColors.EspressoInk,
            selectedLabelColor = Color.White,
            containerColor = WartegColors.PaperCard,
            labelColor = WartegColors.EspressoInk
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = WartegColors.RuleBorder,
            selectedBorderColor = WartegColors.EspressoInk
        ),
        modifier = Modifier.defaultMinSize(minHeight = WartegDimens.MinTouchTarget)
    )
}

@Composable
private fun DailyQuotaSummaryCard(quota: DailyQuotaDto) {
    val ratio = (quota.persen.coerceIn(0, 100)) / 100f
    WartegCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = WartegColors.SandSurface
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kuota Katering Harian",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = WartegColors.EspressoInk
                )
                StatusBadge(
                    label = "${quota.terpakai} / ${quota.kapasitas} box",
                    tone = if (quota.sisa <= 0) WartegTone.BAD else WartegTone.OK
                )
            }
            LinearProgressIndicator(
                progress = { ratio },
                color = if (quota.sisa <= 0) WartegColors.BadRed else WartegColors.TerracottaAccent,
                trackColor = WartegColors.PaperCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            Text(
                text = "Sisa kuota tersedia: ${quota.sisa} box (${quota.persen}% terisi)",
                style = MaterialTheme.typography.bodySmall,
                color = WartegColors.InkSoft
            )
        }
    }
}

@Composable
private fun AdminMenuManagementCard(
    menu: CatalogMenuItemDto,
    isToggling: Boolean,
    onToggleAvailable: (Boolean) -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    WartegCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(WartegDimens.ControlRadius))
                        .background(WartegColors.CreamBackground),
                    contentAlignment = Alignment.Center
                ) {
                    if (menu.fotoUrl.isNotBlank()) {
                        AsyncImage(
                            model = menu.fotoUrl,
                            contentDescription = menu.nama,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.RestaurantMenu,
                            contentDescription = null,
                            tint = WartegColors.EdgeMuted,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadge(
                            label = menuCategoryLabel(menu.kategori),
                            tone = WartegTone.NEUTRAL
                        )
                        StatusBadge(
                            label = if (!menu.aktif) {
                                "Nonaktif"
                            } else if (menu.tersediaHariIni) {
                                "Tersedia"
                            } else {
                                "Tutup"
                            },
                            tone = when {
                                !menu.aktif -> WartegTone.BAD
                                menu.tersediaHariIni -> WartegTone.OK
                                else -> WartegTone.WARN
                            }
                        )
                    }

                    Text(
                        text = menu.nama,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = WartegColors.EspressoInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = "${Formatters.formatRupiah(menu.harga)} / ${menu.unit}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = WartegColors.TerracottaAccent
                    )

                    if (!menu.deskripsi.isNullOrBlank()) {
                        Text(
                            text = menu.deskripsi,
                            style = MaterialTheme.typography.bodySmall,
                            color = WartegColors.InkSoft,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            DashedDivider()

            LeaderLine(
                label = "Stok Harian / Terpesan",
                value = "${menu.stokHariIni} ${menu.unit} (${menu.terpesanHariIni} dipesan)"
            )
            LeaderLine(
                label = "Sisa Stok Tanggal Ini",
                value = "${menu.sisaStokHariIni} ${menu.unit}",
                bold = true,
                valueColor = if (menu.sisaStokHariIni > 0) WartegColors.OkGreen else WartegColors.BadRed
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(WartegDimens.ControlRadius),
                color = WartegColors.CreamBackground,
                border = BorderStroke(1.dp, WartegColors.RuleBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tampilkan pada tanggal ini",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = WartegColors.EspressoInk,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = menu.tersediaHariIni,
                        onCheckedChange = onToggleAvailable,
                        enabled = !isToggling && menu.aktif,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = WartegColors.OkGreen
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WartegSecondaryButton(
                    text = "Edit & Stok",
                    onClick = onEditClick,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                WartegDangerButton(
                    text = "Hapus",
                    onClick = onDeleteClick,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun EditMenuDialog(
    state: MenuHarianUiState,
    onNamaChange: (String) -> Unit,
    onDeskripsiChange: (String) -> Unit,
    onHargaChange: (String) -> Unit,
    onKategoriChange: (String) -> Unit,
    onStokChange: (String) -> Unit,
    onUploadPhoto: (java.io.File) -> Unit,
    onPhotoError: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val mediaCallbacks = rememberImageUploadCallbacks(
        isBusy = state.isUploadingEditFoto || state.isSavingEdit,
        onFileReady = onUploadPhoto,
        onError = onPhotoError
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WartegColors.PaperCard,
        title = {
            Text(
                text = "Edit Menu & Stok (${state.tanggal})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = WartegColors.EspressoInk
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!state.editErrorMessage.isNullOrBlank()) {
                    NoticeBanner(
                        tone = WartegTone.BAD,
                        message = state.editErrorMessage
                    )
                }

                val preview = state.editFotoPreviewUrl
                if (!preview.isNullOrBlank()) {
                    AsyncImage(
                        model = preview,
                        contentDescription = "Foto menu",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(WartegDimens.ControlRadius))
                    )
                }

                ImageSourceButtonsRow(
                    isUploading = state.isUploadingEditFoto,
                    isPreparing = mediaCallbacks.isPreparing,
                    onCaptureCamera = mediaCallbacks.launchCamera,
                    onPickGallery = mediaCallbacks.launchGallery
                )

                OutlinedTextField(
                    value = state.editNama,
                    onValueChange = onNamaChange,
                    label = { Text("Nama Menu *") },
                    singleLine = true,
                    colors = wartegOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Kategori *",
                        style = MaterialTheme.typography.labelMedium,
                        color = WartegColors.InkSoft
                    )
                    MenuCategoryChipRow(
                        selectedCategory = state.editKategori,
                        onSelectCategory = onKategoriChange
                    )
                }

                OutlinedTextField(
                    value = state.editHarga,
                    onValueChange = onHargaChange,
                    label = { Text("Harga (Rp) *") },
                    prefix = { Text("Rp ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = wartegOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = state.editStok,
                    onValueChange = onStokChange,
                    label = { Text("Stok Tanggal Ini (0–${WartegConstants.STOK_MAKS})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = wartegOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = state.editDeskripsi,
                    onValueChange = onDeskripsiChange,
                    label = { Text("Deskripsi") },
                    minLines = 2,
                    maxLines = 3,
                    colors = wartegOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            WartegPrimaryButton(
                text = "Simpan",
                onClick = onSave,
                enabled = !state.isUploadingEditFoto && !mediaCallbacks.isPreparing,
                loading = state.isSavingEdit
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !state.isSavingEdit && !state.isUploadingEditFoto,
                modifier = Modifier.defaultMinSize(minHeight = WartegDimens.MinTouchTarget)
            ) {
                Text("Batal", color = WartegColors.InkSoft)
            }
        }
    )
}
