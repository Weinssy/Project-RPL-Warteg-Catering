package com.wartegpaksanam.app.feature.pos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.wartegpaksanam.app.core.designsystem.DashedDivider
import com.wartegpaksanam.app.core.designsystem.EmptyStateView
import com.wartegpaksanam.app.core.designsystem.LeaderLine
import com.wartegpaksanam.app.core.designsystem.LoadingView
import com.wartegpaksanam.app.core.designsystem.NoticeBanner
import com.wartegpaksanam.app.core.designsystem.QuantityStepper
import com.wartegpaksanam.app.core.designsystem.StatusBadge
import com.wartegpaksanam.app.core.designsystem.WartegCard
import com.wartegpaksanam.app.core.designsystem.WartegColors
import com.wartegpaksanam.app.core.designsystem.WartegDimens
import com.wartegpaksanam.app.core.designsystem.WartegPrimaryButton
import com.wartegpaksanam.app.core.designsystem.WartegSecondaryButton
import com.wartegpaksanam.app.core.designsystem.WartegTone
import com.wartegpaksanam.app.core.util.Formatters
import com.wartegpaksanam.app.data.model.AdminUserDto
import com.wartegpaksanam.app.data.model.CatalogMenuItemDto
import com.wartegpaksanam.app.data.model.StoreConfigDto
import com.wartegpaksanam.app.feature.admin.AdminShellScaffold
import com.wartegpaksanam.app.feature.admin.wartegOutlinedFieldColors
import com.wartegpaksanam.app.navigation.WartegRoutes
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun FastPosScreen(
    viewModel: FastPosViewModel,
    currentAdmin: AdminUserDto?,
    isLoggingOut: Boolean,
    onNavigateRoute: (String) -> Unit,
    onBackToCustomer: () -> Unit,
    onLogout: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    AdminShellScaffold(
        title = "Kasir Harian (Fast POS)",
        subtitle = "Transaksi cepat dine-in & bungkus",
        currentRoute = WartegRoutes.ADMIN_POS,
        currentAdmin = currentAdmin,
        isLoggingOut = isLoggingOut,
        onNavigateRoute = onNavigateRoute,
        onBackToCustomer = onBackToCustomer,
        onLogout = onLogout,
        snackbarHostState = snackbarHostState,
        trailingAction = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = viewModel::openHistorySheet,
                    modifier = Modifier.size(WartegDimens.MinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                        contentDescription = "Riwayat POS hari ini",
                        tint = WartegColors.EspressoInk
                    )
                }
                IconButton(
                    onClick = viewModel::refresh,
                    enabled = !state.isLoading,
                    modifier = Modifier.size(WartegDimens.MinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Muat ulang katalog POS",
                        tint = WartegColors.EspressoInk
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = viewModel::openHistorySheet,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = WartegDimens.MinTouchTarget),
                        shape = RoundedCornerShape(WartegDimens.ControlRadius),
                        color = WartegColors.PaperCard,
                        border = BorderStroke(1.dp, WartegColors.RuleBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Omzet POS Hari Ini",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WartegColors.InkSoft
                                )
                                Text(
                                    text = "${state.todaySummary.jumlahTransaksi} struk • ${Formatters.formatRupiah(state.todaySummary.totalOmzet)}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = WartegColors.EspressoInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                                contentDescription = null,
                                tint = WartegColors.TerracottaAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = viewModel::toggleManageHabisMode,
                        modifier = Modifier.defaultMinSize(
                            minWidth = WartegDimens.MinTouchTarget,
                            minHeight = WartegDimens.MinTouchTarget
                        ),
                        shape = RoundedCornerShape(WartegDimens.ControlRadius),
                        color = if (state.isManageHabisMode) WartegColors.TerracottaAccent else WartegColors.PaperCard,
                        border = BorderStroke(
                            1.dp,
                            if (state.isManageHabisMode) WartegColors.TerracottaAccent else WartegColors.EdgeMuted
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = null,
                                tint = if (state.isManageHabisMode) Color.White else WartegColors.EspressoInk,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (state.isManageHabisMode) "Selesai Atur" else "Atur Habis",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (state.isManageHabisMode) Color.White else WartegColors.EspressoInk,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (state.isManageHabisMode) {
                    NoticeBanner(
                        tone = WartegTone.WARN,
                        title = "Mode Atur Habis Hari Ini",
                        message = "Sakelar hanya mengubah ketersediaan untuk ${Formatters.formatTanggalSingkat(state.todayIso)} (WIB) dan tidak memengaruhi jadwal katering besok."
                    )
                }

                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::updateSearchQuery,
                    placeholder = { Text("Cari menu kasir...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = WartegColors.InkSoft
                        )
                    },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { viewModel.updateSearchQuery("") },
                                modifier = Modifier.size(WartegDimens.MinTouchTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Hapus pencarian",
                                    tint = WartegColors.InkSoft
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(WartegDimens.ControlRadius),
                    colors = wartegOutlinedFieldColors(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth()
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(POS_CATEGORIES, key = { it.key }) { cat ->
                        val selected = state.selectedCategory == cat.key
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.selectCategory(cat.key) },
                            label = {
                                Text(
                                    text = cat.label,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            shape = RoundedCornerShape(WartegDimens.ControlRadius),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WartegColors.TerracottaAccent,
                                selectedLabelColor = Color.White,
                                containerColor = WartegColors.PaperCard,
                                labelColor = WartegColors.EspressoInk
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = WartegColors.RuleBorder,
                                selectedBorderColor = WartegColors.TerracottaAccent
                            ),
                            modifier = Modifier.defaultMinSize(
                                minWidth = WartegDimens.MinTouchTarget,
                                minHeight = WartegDimens.MinTouchTarget
                            )
                        )
                    }
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    NoticeBanner(
                        tone = WartegTone.BAD,
                        message = state.errorMessage.orEmpty()
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when {
                    state.isLoading && state.menus.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            LoadingView(message = "Memuat katalog Fast POS...")
                        }
                    }

                    state.filteredMenus.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateView(
                                message = "Tidak ada menu kasir yang cocok dengan filter saat ini.",
                                actionLabel = if (state.selectedCategory != "semua" || state.searchQuery.isNotBlank()) {
                                    "Reset Filter"
                                } else {
                                    "Muat Ulang"
                                },
                                onAction = {
                                    if (state.selectedCategory != "semua" || state.searchQuery.isNotBlank()) {
                                        viewModel.selectCategory("semua")
                                        viewModel.updateSearchQuery("")
                                    } else {
                                        viewModel.refresh()
                                    }
                                }
                            )
                        }
                    }

                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 162.dp),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(state.filteredMenus, key = { it.id }) { menu ->
                                val qty = state.cartQuantities[menu.id] ?: 0
                                val isToggling = menu.id in state.togglingMenuIds
                                PosMenuCard(
                                    menu = menu,
                                    qty = qty,
                                    isManageHabisMode = state.isManageHabisMode,
                                    isToggling = isToggling,
                                    onAddOrIncrement = { viewModel.addOrIncrementMenu(menu) },
                                    onDecrement = { viewModel.decrementMenu(menu) },
                                    onToggleHabis = { viewModel.toggleMenuAvailability(menu) }
                                )
                            }
                        }
                    }
                }
            }

            PosBottomCheckoutBar(
                totalItem = state.totalItem,
                totalHarga = state.totalHarga,
                onClearCart = viewModel::clearCart,
                onCheckoutClick = viewModel::openCheckoutSheet
            )
        }
    }

    if (state.showCheckoutSheet) {
        PosCheckoutSheet(
            state = state,
            onDismiss = viewModel::dismissCheckoutSheet,
            onSelectOrderType = viewModel::selectOrderType,
            onSelectPaymentMethod = viewModel::selectPaymentMethod,
            onIncrementItem = viewModel::addOrIncrementMenu,
            onDecrementItem = viewModel::decrementMenu,
            onCashInputChange = viewModel::onCashInputChange,
            onSelectCashPreset = viewModel::setCashPreset,
            onCatatanChange = viewModel::onCatatanChange,
            onSubmit = viewModel::submitTransaction
        )
    }

    if (state.showHistorySheet) {
        PosHistorySheet(
            todayIso = state.todayIso,
            summary = state.todaySummary,
            transactions = state.todayTransactions,
            isLoading = state.isHistoryLoading,
            onRefresh = viewModel::refreshHistory,
            onSelectTransaction = { tx ->
                viewModel.dismissHistorySheet()
                viewModel.openStruk(tx)
            },
            onDismiss = viewModel::dismissHistorySheet
        )
    }

    state.activeStrukTransaction?.let { strukTx ->
        PosStrukDialog(
            transaction = strukTx,
            onDismiss = viewModel::dismissStruk,
            onNewTransaction = viewModel::startNewTransaction,
            onShareFailed = { err ->
                scope.launch { snackbarHostState.showSnackbar(err) }
            }
        )
    }
}

@Composable
private fun PosMenuCard(
    menu: CatalogMenuItemDto,
    qty: Int,
    isManageHabisMode: Boolean,
    isToggling: Boolean,
    onAddOrIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onToggleHabis: () -> Unit
) {
    // Ketersediaan di Fast POS hanya bergantung pada tersediaHariIni (mengabaikan kuota/stok katering).
    val isAvailable = menu.tersediaHariIni
    val cardContainer = if (isAvailable) WartegColors.PaperCard else WartegColors.SandSurface
    val cardBorder = if (qty > 0 && isAvailable) WartegColors.TerracottaAccent else WartegColors.RuleBorder
    val contentAlpha = if (isAvailable) 1f else 0.52f

    WartegCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = cardContainer,
        borderColor = cardBorder,
        contentPadding = PaddingValues(12.dp),
        onClick = if (!isManageHabisMode && isAvailable && qty == 0) onAddOrIncrement else null
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(WartegDimens.ControlRadius))
                    .background(WartegColors.CreamBackground)
                    .alpha(contentAlpha),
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
                        modifier = Modifier.size(30.dp)
                    )
                }

                if (!isAvailable) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        StatusBadge(label = "Habis", tone = WartegTone.BAD)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadge(
                    label = menu.kategori.uppercase(Locale.ROOT),
                    tone = WartegTone.NEUTRAL
                )
                if (!isAvailable) {
                    StatusBadge(label = "Habis", tone = WartegTone.BAD)
                }
            }

            Text(
                text = menu.nama,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = WartegColors.EspressoInk.copy(alpha = contentAlpha),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
            )

            Text(
                text = "${Formatters.formatRupiah(menu.harga)} / ${menu.unit}",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (isAvailable) WartegColors.TerracottaAccent else WartegColors.InkSoft
            )

            if (isManageHabisMode) {
                if (isAvailable) {
                    WartegSecondaryButton(
                        text = "Tandai Habis",
                        onClick = onToggleHabis,
                        loading = isToggling,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    WartegPrimaryButton(
                        text = "Tersedia Lagi",
                        onClick = onToggleHabis,
                        loading = isToggling,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else if (!isAvailable) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = WartegDimens.MinTouchTarget),
                    shape = RoundedCornerShape(WartegDimens.ControlRadius),
                    color = WartegColors.BadRedBg,
                    border = BorderStroke(1.dp, WartegColors.BadRed.copy(alpha = 0.2f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Habis Hari Ini",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = WartegColors.BadRed
                        )
                    }
                }
            } else if (qty == 0) {
                WartegSecondaryButton(
                    text = "Tambah",
                    onClick = onAddOrIncrement,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    QuantityStepper(
                        qty = qty,
                        onDecrement = onDecrement,
                        onIncrement = onAddOrIncrement,
                        min = 0,
                        max = Int.MAX_VALUE
                    )
                }
            }
        }
    }
}

@Composable
private fun PosBottomCheckoutBar(
    totalItem: Int,
    totalHarga: Int,
    onClearCart: () -> Unit,
    onCheckoutClick: () -> Unit
) {
    Surface(
        color = WartegColors.PaperCard,
        contentColor = WartegColors.EspressoInk
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = WartegColors.RuleBorder, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (totalItem > 0) "$totalItem item dipilih" else "Keranjang kasir kosong",
                        style = MaterialTheme.typography.labelMedium,
                        color = WartegColors.InkSoft
                    )
                    Text(
                        text = Formatters.formatRupiah(totalHarga),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (totalItem > 0) WartegColors.TerracottaAccent else WartegColors.InkSoft
                    )
                }

                if (totalItem > 0) {
                    TextButton(
                        onClick = onClearCart,
                        modifier = Modifier.defaultMinSize(
                            minWidth = WartegDimens.MinTouchTarget,
                            minHeight = WartegDimens.MinTouchTarget
                        )
                    ) {
                        Text(
                            text = "Reset",
                            color = WartegColors.InkSoft,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                WartegPrimaryButton(
                    text = "Bayar",
                    onClick = onCheckoutClick,
                    enabled = totalItem > 0
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PosCheckoutSheet(
    state: FastPosUiState,
    onDismiss: () -> Unit,
    onSelectOrderType: (PosOrderType) -> Unit,
    onSelectPaymentMethod: (PosPaymentMethod) -> Unit,
    onIncrementItem: (CatalogMenuItemDto) -> Unit,
    onDecrementItem: (CatalogMenuItemDto) -> Unit,
    onCashInputChange: (String) -> Unit,
    onSelectCashPreset: (Int) -> Unit,
    onCatatanChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = WartegColors.CreamBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 660.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Pembayaran Fast POS",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = WartegColors.EspressoInk
            )

            Text(
                text = "Tipe Pesanan",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = WartegColors.EspressoInk
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PosOrderType.entries.forEach { type ->
                    val selected = state.tipePesanan == type
                    PosToggleChip(
                        label = type.label,
                        selected = selected,
                        onClick = { onSelectOrderType(type) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            WartegCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Rincian Pesanan (${state.totalItem} item)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = WartegColors.EspressoInk
                    )
                    state.cartItems.forEach { cartItem ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cartItem.menu.nama,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = WartegColors.EspressoInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${Formatters.formatRupiah(cartItem.menu.harga)} x ${cartItem.jumlah} = ${Formatters.formatRupiah(cartItem.subtotal)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = WartegColors.InkSoft
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            QuantityStepper(
                                qty = cartItem.jumlah,
                                onDecrement = { onDecrementItem(cartItem.menu) },
                                onIncrement = { onIncrementItem(cartItem.menu) },
                                min = 0,
                                max = Int.MAX_VALUE
                            )
                        }
                    }
                    DashedDivider()
                    LeaderLine(
                        label = "Total Tagihan",
                        value = Formatters.formatRupiah(state.totalHarga),
                        bold = true,
                        valueColor = WartegColors.TerracottaAccent
                    )
                }
            }

            OutlinedTextField(
                value = state.catatan,
                onValueChange = onCatatanChange,
                label = { Text("Catatan Pesanan (Opsional)") },
                placeholder = { Text("Contoh: Tanpa sambal, kuah dipisah") },
                singleLine = true,
                shape = RoundedCornerShape(WartegDimens.ControlRadius),
                colors = wartegOutlinedFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Metode Pembayaran",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = WartegColors.EspressoInk
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PosPaymentMethod.entries.forEach { method ->
                    val selected = state.metodeBayar == method
                    PosToggleChip(
                        label = method.label,
                        selected = selected,
                        onClick = { onSelectPaymentMethod(method) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (method == PosPaymentMethod.TUNAI) {
                                    Icons.Outlined.Payments
                                } else {
                                    Icons.Outlined.QrCode2
                                },
                                contentDescription = null,
                                tint = if (selected) Color.White else WartegColors.EspressoInk,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (state.metodeBayar == PosPaymentMethod.TUNAI) {
                PosTunaiPaymentSection(
                    totalHarga = state.totalHarga,
                    cashInput = state.cashInput,
                    uangDiterimaTunai = state.uangDiterimaTunai,
                    paymentCalc = state.paymentCalc,
                    onCashInputChange = onCashInputChange,
                    onSelectCashPreset = onSelectCashPreset
                )
            } else {
                PosQrisPaymentSection(
                    totalHarga = state.totalHarga,
                    config = state.config
                )
            }

            if (!state.checkoutErrorMessage.isNullOrBlank()) {
                NoticeBanner(
                    tone = WartegTone.BAD,
                    message = state.checkoutErrorMessage.orEmpty()
                )
            }

            val submitLabel = if (state.metodeBayar == PosPaymentMethod.QRIS) {
                "QRIS Terbayar & Simpan"
            } else {
                "Bayar & Simpan Struk"
            }
            WartegPrimaryButton(
                text = submitLabel,
                onClick = onSubmit,
                loading = state.isSubmitting,
                enabled = state.paymentCalc.valid && !state.isSubmitting,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PosTunaiPaymentSection(
    totalHarga: Int,
    cashInput: String,
    uangDiterimaTunai: Int,
    paymentCalc: com.wartegpaksanam.app.core.util.PosPaymentCalcResult,
    onCashInputChange: (String) -> Unit,
    onSelectCashPreset: (Int) -> Unit
) {
    val presets = listOf(
        "Pas" to totalHarga,
        "20rb" to 20_000,
        "50rb" to 50_000,
        "100rb" to 100_000
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { (label, amount) ->
                val isSelected = uangDiterimaTunai == amount && cashInput.isNotBlank()
                Surface(
                    onClick = { onSelectCashPreset(amount) },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(
                            minWidth = WartegDimens.MinTouchTarget,
                            minHeight = WartegDimens.MinTouchTarget
                        ),
                    shape = RoundedCornerShape(WartegDimens.ControlRadius),
                    color = if (isSelected) WartegColors.TerracottaAccent else WartegColors.PaperCard,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) WartegColors.TerracottaAccent else WartegColors.RuleBorder
                    )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (isSelected) Color.White else WartegColors.EspressoInk,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = cashInput,
            onValueChange = onCashInputChange,
            label = { Text("Uang Diterima (Rp)") },
            placeholder = { Text("Masukkan nominal tunai") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done
            ),
            shape = RoundedCornerShape(WartegDimens.ControlRadius),
            colors = wartegOutlinedFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        if (paymentCalc.valid) {
            NoticeBanner(
                tone = WartegTone.OK,
                title = "Kembalian: ${Formatters.formatRupiah(paymentCalc.kembalian)}",
                message = "Uang diterima ${Formatters.formatRupiah(paymentCalc.uangDiterima)} untuk tagihan ${Formatters.formatRupiah(totalHarga)}."
            )
        } else {
            val kurang = maxOf(0, totalHarga - uangDiterimaTunai)
            NoticeBanner(
                tone = WartegTone.WARN,
                title = "Nominal Belum Mencukupi",
                message = if (uangDiterimaTunai <= 0) {
                    "Pilih nominal cepat atau masukkan uang tunai minimal ${Formatters.formatRupiah(totalHarga)}."
                } else {
                    "Kurang ${Formatters.formatRupiah(kurang)} dari total tagihan ${Formatters.formatRupiah(totalHarga)}."
                }
            )
        }
    }
}

@Composable
private fun PosQrisPaymentSection(
    totalHarga: Int,
    config: StoreConfigDto?
) {
    val qrisUrl = config?.qrisGambarUrl.orEmpty()

    WartegCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = config?.qrisNamaMerchant?.takeIf { it.isNotBlank() } ?: "QRIS Kasir Warteg Pak Sanam",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = WartegColors.EspressoInk,
                textAlign = TextAlign.Center
            )
            if (!config?.qrisNmid.isNullOrBlank()) {
                Text(
                    text = "NMID: ${config?.qrisNmid}",
                    style = MaterialTheme.typography.bodySmall,
                    color = WartegColors.InkSoft,
                    textAlign = TextAlign.Center
                )
            }

            if (qrisUrl.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.65f)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(WartegDimens.CardRadius))
                        .background(WartegColors.CreamBackground),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = qrisUrl,
                        contentDescription = "QRIS Pembayaran Fast POS",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                    )
                }
            } else {
                NoticeBanner(
                    tone = WartegTone.WARN,
                    message = "Gambar QRIS merchant belum tersedia. Pastikan pelanggan memindai QRIS fisik di meja kasir."
                )
            }

            if (!config?.qrisInstruksi.isNullOrBlank()) {
                Text(
                    text = config?.qrisInstruksi.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = WartegColors.InkSoft,
                    textAlign = TextAlign.Center
                )
            }

            DashedDivider()
            LeaderLine(
                label = "Nominal Scan QRIS",
                value = Formatters.formatRupiah(totalHarga),
                bold = true,
                valueColor = WartegColors.TerracottaAccent
            )
            LeaderLine(
                label = "Kembalian",
                value = Formatters.formatRupiah(0),
                valueColor = WartegColors.OkGreen
            )
        }
    }
}

@Composable
private fun PosToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    Surface(
        onClick = onClick,
        modifier = modifier.defaultMinSize(
            minWidth = WartegDimens.MinTouchTarget,
            minHeight = WartegDimens.MinTouchTarget
        ),
        shape = RoundedCornerShape(WartegDimens.ControlRadius),
        color = if (selected) WartegColors.TerracottaAccent else WartegColors.PaperCard,
        border = BorderStroke(
            1.dp,
            if (selected) WartegColors.TerracottaAccent else WartegColors.RuleBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (selected) Color.White else WartegColors.EspressoInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
