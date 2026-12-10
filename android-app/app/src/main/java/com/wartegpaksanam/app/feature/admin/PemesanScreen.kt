package com.wartegpaksanam.app.feature.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.wartegpaksanam.app.core.util.WhatsAppHelper
import com.wartegpaksanam.app.data.model.AdminUserDto
import com.wartegpaksanam.app.data.model.OrderWithDetailsDto
import com.wartegpaksanam.app.data.model.toWaOrderPayload
import com.wartegpaksanam.app.navigation.WartegRoutes
import kotlinx.coroutines.launch

private data class FilterChipOption(
    val value: String,
    val label: String
)

private val KITCHEN_STATUS_FILTERS = listOf(
    FilterChipOption("", "Semua Status"),
    FilterChipOption("Menunggu Konfirmasi", "Menunggu"),
    FilterChipOption("Sedang Dimasak", "Dimasak"),
    FilterChipOption("Siap Diambil", "Siap Diambil"),
    FilterChipOption("Selesai", "Selesai"),
    FilterChipOption("Dibatalkan", "Dibatalkan")
)

private val PAYMENT_STATUS_FILTERS = listOf(
    FilterChipOption("", "Semua Bayar"),
    FilterChipOption("berhasil", "Lunas"),
    FilterChipOption("menunggu_verifikasi", "Menunggu Verifikasi"),
    FilterChipOption("belum_dibayar", "Belum Bayar"),
    FilterChipOption("ditolak", "Ditolak")
)

@Composable
fun PemesanScreen(
    viewModel: PemesanViewModel,
    currentAdmin: AdminUserDto?,
    isLoggingOut: Boolean,
    onNavigateRoute: (String) -> Unit,
    onOpenInvoice: (kode: String, token: String) -> Unit,
    onBackToCustomer: () -> Unit,
    onLogout: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var pendingCancelOrder by remember { mutableStateOf<OrderWithDetailsDto?>(null) }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    fun launchWhatsApp(order: OrderWithDetailsDto) {
        val waEvent = resolveWaEventForOrder(order) ?: return
        val url = WhatsAppHelper.buildAdminNotifyWaUrl(
            order = order.toWaOrderPayload(),
            event = waEvent,
            alasanTolak = order.alasanTolak
        )
        if (!WhatsAppHelper.openWhatsAppUrl(context, url)) {
            scope.launch {
                snackbarHostState.showSnackbar("Aplikasi WhatsApp tidak ditemukan di perangkat ini.")
            }
        }
    }

    AdminShellScaffold(
        title = "Daftar Pemesan",
        subtitle = "Pantau dapur, invoice, dan notifikasi WA",
        currentRoute = WartegRoutes.ADMIN_PEMESAN,
        currentAdmin = currentAdmin,
        isLoggingOut = isLoggingOut,
        snackbarHostState = snackbarHostState,
        onNavigateRoute = onNavigateRoute,
        onBackToCustomer = onBackToCustomer,
        onLogout = onLogout,
        trailingAction = {
            IconButton(
                onClick = viewModel::loadOrders,
                enabled = !state.isLoading,
                modifier = Modifier.size(WartegDimens.MinTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Muat ulang pemesan",
                    tint = WartegColors.EspressoInk
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PemesanFilterCard(
                    searchQuery = state.searchQuery,
                    tanggalFilter = state.tanggalFilter,
                    statusFilter = state.statusFilter,
                    statusBayarFilter = state.statusBayarFilter,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onSearchSubmit = viewModel::applySearch,
                    onPickDate = { showDatePicker = true },
                    onClearDate = { viewModel.onTanggalFilterChange("") },
                    onStatusFilterChange = viewModel::onStatusFilterChange,
                    onStatusBayarFilterChange = viewModel::onStatusBayarFilterChange,
                    onResetAll = viewModel::resetFilters
                )
            }

            if (!state.errorMessage.isNullOrBlank()) {
                item {
                    NoticeBanner(
                        tone = WartegTone.BAD,
                        message = state.errorMessage.orEmpty()
                    )
                }
            }

            when {
                state.isLoading && state.orders.isEmpty() -> {
                    item {
                        LoadingView(message = "Memuat daftar pemesan...")
                    }
                }
                state.orders.isEmpty() -> {
                    item {
                        EmptyStateView(
                            message = "Tidak ada pesanan yang cocok dengan filter saat ini.",
                            actionLabel = "Reset Filter",
                            onAction = viewModel::resetFilters
                        )
                    }
                }
                else -> {
                    items(state.orders, key = { it.id }) { order ->
                        PemesanOrderCard(
                            order = order,
                            isUpdating = state.updatingOrderId == order.id,
                            onOpenDetail = { viewModel.selectOrder(order) },
                            onUpdateStatus = { nextStatus ->
                                if (nextStatus == "Dibatalkan") {
                                    pendingCancelOrder = order
                                } else {
                                    viewModel.updateOrderStatus(order, nextStatus)
                                }
                            },
                            onOpenInvoice = {
                                val token = order.tokenNota
                                if (!token.isNullOrBlank()) {
                                    onOpenInvoice(order.kode, token)
                                } else {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Token nota tidak tersedia untuk pesanan ini.")
                                    }
                                }
                            },
                            onNotifyWa = { launchWhatsApp(order) }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showDatePicker) {
        AdminDatePickerDialog(
            initialIsoDate = state.tanggalFilter,
            onDateSelected = viewModel::onTanggalFilterChange,
            onDismiss = { showDatePicker = false }
        )
    }

    state.selectedOrder?.let { selected ->
        PemesanOrderDetailDialog(
            order = selected,
            isUpdating = state.updatingOrderId == selected.id,
            onUpdateStatus = { nextStatus ->
                if (nextStatus == "Dibatalkan") {
                    pendingCancelOrder = selected
                } else {
                    viewModel.updateOrderStatus(selected, nextStatus)
                }
            },
            onOpenInvoice = {
                val token = selected.tokenNota
                if (!token.isNullOrBlank()) {
                    viewModel.dismissOrderDetail()
                    onOpenInvoice(selected.kode, token)
                } else {
                    scope.launch {
                        snackbarHostState.showSnackbar("Token nota tidak tersedia untuk pesanan ini.")
                    }
                }
            },
            onNotifyWa = { launchWhatsApp(selected) },
            onDismiss = viewModel::dismissOrderDetail
        )
    }

    pendingCancelOrder?.let { orderToCancel ->
        AlertDialog(
            onDismissRequest = { pendingCancelOrder = null },
            containerColor = WartegColors.PaperCard,
            title = {
                Text(
                    text = "Batalkan Pesanan ${orderToCancel.kode}?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = WartegColors.EspressoInk
                )
            },
            text = {
                Text(
                    text = "Pesanan atas nama ${orderToCancel.namaPelanggan} akan ditandai Dibatalkan dan kuota harian dikembalikan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WartegColors.InkSoft
                )
            },
            confirmButton = {
                WartegDangerButton(
                    text = "Ya, Batalkan",
                    onClick = {
                        pendingCancelOrder = null
                        viewModel.updateOrderStatus(orderToCancel, "Dibatalkan")
                    }
                )
            },
            dismissButton = {
                WartegSecondaryButton(
                    text = "Kembali",
                    onClick = { pendingCancelOrder = null }
                )
            }
        )
    }
}

@Composable
private fun PemesanFilterCard(
    searchQuery: String,
    tanggalFilter: String,
    statusFilter: String,
    statusBayarFilter: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onPickDate: () -> Unit,
    onClearDate: () -> Unit,
    onStatusFilterChange: (String) -> Unit,
    onStatusBayarFilterChange: (String) -> Unit,
    onResetAll: () -> Unit
) {
    WartegCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                label = { Text("Cari kode, nama, atau no. WA") },
                singleLine = true,
                trailingIcon = {
                    Row {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    onSearchQueryChange("")
                                    onSearchSubmit()
                                },
                                modifier = Modifier.size(WartegDimens.MinTouchTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Hapus pencarian",
                                    tint = WartegColors.InkSoft
                                )
                            }
                        }
                        IconButton(
                            onClick = onSearchSubmit,
                            modifier = Modifier.size(WartegDimens.MinTouchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = "Cari pesanan",
                                tint = WartegColors.TerracottaAccent
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                colors = wartegOutlinedFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WartegSecondaryButton(
                    text = if (tanggalFilter.isBlank()) {
                        "Semua Tanggal"
                    } else {
                        Formatters.formatTanggalSingkat(tanggalFilter)
                    },
                    onClick = onPickDate,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.weight(1f)
                )

                if (tanggalFilter.isNotBlank()) {
                    WartegSecondaryButton(
                        text = "Hapus Tgl",
                        onClick = onClearDate
                    )
                }
                if (tanggalFilter.isNotBlank() || statusFilter.isNotBlank() || statusBayarFilter.isNotBlank() || searchQuery.isNotBlank()) {
                    WartegSecondaryButton(
                        text = "Reset",
                        onClick = onResetAll
                    )
                }
            }

            Text(
                text = "Status Dapur",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = WartegColors.InkSoft
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(KITCHEN_STATUS_FILTERS, key = { "k_${it.value}" }) { opt ->
                    FilterChipBox(
                        label = opt.label,
                        selected = statusFilter == opt.value,
                        onClick = { onStatusFilterChange(opt.value) }
                    )
                }
            }

            Text(
                text = "Status Pembayaran",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = WartegColors.InkSoft
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PAYMENT_STATUS_FILTERS, key = { "p_${it.value}" }) { opt ->
                    FilterChipBox(
                        label = opt.label,
                        selected = statusBayarFilter == opt.value,
                        onClick = { onStatusBayarFilterChange(opt.value) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChipBox(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.defaultMinSize(minHeight = WartegDimens.MinTouchTarget),
        shape = RoundedCornerShape(WartegDimens.ControlRadius),
        color = if (selected) WartegColors.EspressoInk else WartegColors.CreamBackground,
        contentColor = if (selected) WartegColors.CreamBackground else WartegColors.EspressoInk,
        border = BorderStroke(
            1.dp,
            if (selected) WartegColors.EspressoInk else WartegColors.RuleBorder
        )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PemesanOrderCard(
    order: OrderWithDetailsDto,
    isUpdating: Boolean,
    onOpenDetail: () -> Unit,
    onUpdateStatus: (String) -> Unit,
    onOpenInvoice: () -> Unit,
    onNotifyWa: () -> Unit
) {
    val isPaid = Formatters.isPaidStatus(order.statusBayar)
    val payMeta = Formatters.getPaymentStatusMeta(order.statusBayar)
    val kitchenMeta = Formatters.getKitchenStatusMeta(order.status)
    val nextStatuses = validNextKitchenStatuses(order.status, isPaid)

    val primaryNextStatus = when {
        "Sedang Dimasak" in nextStatuses -> "Sedang Dimasak"
        "Siap Diambil" in nextStatuses -> "Siap Diambil"
        "Selesai" in nextStatuses -> "Selesai"
        else -> null
    }

    WartegCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = order.kode,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = WartegColors.TerracottaAccent
                    )
                    Text(
                        text = order.namaPelanggan,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = WartegColors.EspressoInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "WA: ${order.noWa}",
                        style = MaterialTheme.typography.bodySmall,
                        color = WartegColors.InkSoft
                    )
                    Text(
                        text = "Ambil ${Formatters.formatTanggalSingkat(order.tanggalAmbil)}, ${Formatters.formatJamWib(order.jamAmbil)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = WartegColors.InkSoft
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = Formatters.formatRupiah(order.nominalBayar),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = WartegColors.EspressoInk
                    )
                    Text(
                        text = "${order.totalBox} box",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = WartegColors.InkSoft
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusBadge(label = payMeta.label, tone = payMeta.tone)
                StatusBadge(label = kitchenMeta.label, tone = kitchenMeta.tone)
            }

            if (primaryNextStatus != null) {
                val actionLabel = when (primaryNextStatus) {
                    "Sedang Dimasak" -> "Mulai Masak"
                    "Siap Diambil" -> "Tandai Siap Diambil"
                    "Selesai" -> "Tandai Selesai"
                    else -> primaryNextStatus
                }
                WartegPrimaryButton(
                    text = if (isUpdating) "Menyimpan..." else actionLabel,
                    onClick = { onUpdateStatus(primaryNextStatus) },
                    enabled = !isUpdating,
                    loading = isUpdating,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WartegSecondaryButton(
                    text = "Detail & Aksi",
                    onClick = onOpenDetail,
                    modifier = Modifier.weight(1f)
                )
                if (!order.tokenNota.isNullOrBlank()) {
                    WartegSecondaryButton(
                        text = "Buka Invoice",
                        onClick = onOpenInvoice,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (resolveWaEventForOrder(order) != null) {
                WartegSecondaryButton(
                    text = "Kabari Pelanggan (WA)",
                    onClick = onNotifyWa,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Chat,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun PemesanOrderDetailDialog(
    order: OrderWithDetailsDto,
    isUpdating: Boolean,
    onUpdateStatus: (String) -> Unit,
    onOpenInvoice: () -> Unit,
    onNotifyWa: () -> Unit,
    onDismiss: () -> Unit
) {
    val isPaid = Formatters.isPaidStatus(order.statusBayar)
    val payMeta = Formatters.getPaymentStatusMeta(order.statusBayar)
    val kitchenMeta = Formatters.getKitchenStatusMeta(order.status)
    val validTransitions = validNextKitchenStatuses(order.status, isPaid)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WartegColors.PaperCard,
        titleContentColor = WartegColors.EspressoInk,
        textContentColor = WartegColors.EspressoInk,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Detail ${order.kode}",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "${order.namaPelanggan} • ${order.noWa}",
                    style = MaterialTheme.typography.bodySmall,
                    color = WartegColors.InkSoft
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(label = payMeta.label, tone = payMeta.tone)
                    StatusBadge(label = kitchenMeta.label, tone = kitchenMeta.tone)
                }

                Text(
                    text = "Ambil ${Formatters.formatTanggalIndo(order.tanggalAmbil)}, ${Formatters.formatJamWib(order.jamAmbil)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = WartegColors.InkSoft
                )

                DashedDivider()

                order.items.forEach { item ->
                    LeaderLine(
                        label = "${item.namaMenu ?: "Menu #${item.menuId}"} x ${item.jumlah} ${item.unit}",
                        value = Formatters.formatRupiah(item.subtotal)
                    )
                }

                DashedDivider()

                LeaderLine(
                    label = "Subtotal (${order.totalBox} box)",
                    value = Formatters.formatRupiah(order.totalHarga)
                )
                if (order.diskon > 0) {
                    LeaderLine(
                        label = "Voucher Diskon 5%",
                        value = "-${Formatters.formatRupiah(order.diskon)}",
                        valueColor = WartegColors.OkGreen
                    )
                }
                LeaderLine(
                    label = "Total Tagihan Bersih",
                    value = Formatters.formatRupiah(order.nominalBayar),
                    bold = true
                )

                if (!order.catatan.isNullOrBlank()) {
                    NoticeBanner(
                        tone = WartegTone.NEUTRAL,
                        title = "Catatan Pelanggan",
                        message = order.catatan
                    )
                }

                if (validTransitions.isNotEmpty()) {
                    Text(
                        text = "Ubah Status Dapur",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = WartegColors.EspressoInk
                    )
                    validTransitions.forEach { nextStatus ->
                        if (nextStatus == "Dibatalkan") {
                            WartegDangerButton(
                                text = "Batalkan Pesanan",
                                onClick = { onUpdateStatus(nextStatus) },
                                enabled = !isUpdating,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            WartegPrimaryButton(
                                text = "Ubah ke: $nextStatus",
                                onClick = { onUpdateStatus(nextStatus) },
                                enabled = !isUpdating,
                                loading = isUpdating,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                if (!order.tokenNota.isNullOrBlank()) {
                    WartegSecondaryButton(
                        text = "Buka Invoice",
                        onClick = onOpenInvoice,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (resolveWaEventForOrder(order) != null) {
                    WartegSecondaryButton(
                        text = "Kabari Pelanggan (WA)",
                        onClick = onNotifyWa,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Chat,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            WartegSecondaryButton(
                text = "Tutup",
                onClick = onDismiss
            )
        }
    )
}
