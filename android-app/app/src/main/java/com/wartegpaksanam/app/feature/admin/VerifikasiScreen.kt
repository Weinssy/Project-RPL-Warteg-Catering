package com.wartegpaksanam.app.feature.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ZoomIn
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import com.wartegpaksanam.app.core.util.WhatsAppHelper
import com.wartegpaksanam.app.data.model.AdminUserDto
import com.wartegpaksanam.app.data.model.OrderWithDetailsDto
import com.wartegpaksanam.app.data.model.toWaOrderPayload
import com.wartegpaksanam.app.navigation.WartegRoutes
import kotlinx.coroutines.launch

@Composable
fun VerifikasiScreen(
    viewModel: VerifikasiViewModel,
    currentAdmin: AdminUserDto?,
    isLoggingOut: Boolean,
    onNavigateRoute: (String) -> Unit,
    onBackToCustomer: () -> Unit,
    onLogout: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    AdminShellScaffold(
        title = "Verifikasi Pembayaran",
        subtitle = "Cocokkan nominal & bukti QRIS asli",
        currentRoute = WartegRoutes.ADMIN_VERIFIKASI,
        currentAdmin = currentAdmin,
        isLoggingOut = isLoggingOut,
        snackbarHostState = snackbarHostState,
        onNavigateRoute = onNavigateRoute,
        onBackToCustomer = onBackToCustomer,
        onLogout = onLogout,
        trailingAction = {
            IconButton(
                onClick = viewModel::refresh,
                enabled = !state.isLoading,
                modifier = Modifier.size(WartegDimens.MinTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Muat ulang verifikasi",
                    tint = WartegColors.EspressoInk
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(VERIFIKASI_FILTER_TABS, key = { it.key }) { tab ->
                    val selected = state.selectedFilter == tab.key
                    Surface(
                        onClick = { viewModel.selectFilter(tab.key) },
                        modifier = Modifier.defaultMinSize(minHeight = WartegDimens.MinTouchTarget),
                        shape = RoundedCornerShape(WartegDimens.ControlRadius),
                        color = if (selected) WartegColors.EspressoInk else WartegColors.PaperCard,
                        contentColor = if (selected) WartegColors.CreamBackground else WartegColors.EspressoInk,
                        border = BorderStroke(
                            1.dp,
                            if (selected) WartegColors.EspressoInk else WartegColors.RuleBorder
                        )
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            when {
                state.isLoading && state.orders.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        LoadingView(message = "Memuat antrean verifikasi pembayaran...")
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!state.errorMessage.isNullOrBlank()) {
                            item {
                                NoticeBanner(
                                    tone = WartegTone.BAD,
                                    message = state.errorMessage.orEmpty()
                                )
                            }
                        }

                        if (state.orders.isEmpty()) {
                            item {
                                EmptyStateView(
                                    message = "Tidak ada pesanan pada kategori verifikasi ini.",
                                    actionLabel = "Muat Ulang",
                                    onAction = viewModel::refresh
                                )
                            }
                        } else {
                            items(state.orders, key = { it.id }) { order ->
                                VerifikasiOrderCard(
                                    order = order,
                                    isProcessing = state.processingOrderId == order.id,
                                    onZoomProof = { url -> viewModel.openZoomImage(url) },
                                    onApprove = { viewModel.approvePayment(order) },
                                    onReject = { viewModel.openRejectDialog(order) },
                                    onNotifyWa = {
                                        val waEvent = resolveWaEventForOrder(order)
                                        if (waEvent != null) {
                                            val waUrl = WhatsAppHelper.buildAdminNotifyWaUrl(
                                                order = order.toWaOrderPayload(),
                                                event = waEvent,
                                                alasanTolak = order.alasanTolak
                                            )
                                            val opened = WhatsAppHelper.openWhatsAppUrl(context, waUrl)
                                            if (!opened) {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Aplikasi WhatsApp tidak ditemukan di perangkat ini.")
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        }

                        item { Spacer(modifier = Modifier.height(12.dp)) }
                    }
                }
            }
        }
    }

    state.rejectTarget?.let { target ->
        RejectReasonDialog(
            orderCode = target.kode,
            reason = state.rejectReason,
            errorMessage = state.rejectReasonError,
            isSubmitting = state.processingOrderId == target.id,
            onReasonChange = viewModel::onRejectReasonChange,
            onConfirm = viewModel::submitReject,
            onDismiss = viewModel::dismissRejectDialog
        )
    }

    state.zoomImageUrl?.let { imageUrl ->
        FullScreenZoomImageDialog(
            imageUrl = imageUrl,
            onDismiss = viewModel::dismissZoomImage
        )
    }
}

@Composable
private fun VerifikasiOrderCard(
    order: OrderWithDetailsDto,
    isProcessing: Boolean,
    onZoomProof: (String) -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onNotifyWa: () -> Unit
) {
    val payMeta = Formatters.getPaymentStatusMeta(order.statusBayar)
    val kitchenMeta = Formatters.getKitchenStatusMeta(order.status)
    val isPaid = Formatters.isPaidStatus(order.statusBayar)
    val canApprove = canApprovePayment(order)
    val proofUrl = order.buktiBayarUrl?.takeIf { it.isNotBlank() }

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
                        text = "WA: ${order.noWa} • ${order.totalBox} box",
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
                    StatusBadge(label = payMeta.label, tone = payMeta.tone)
                    StatusBadge(label = kitchenMeta.label, tone = kitchenMeta.tone)
                }
            }

            DashedDivider()

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LeaderLine(
                    label = "Subtotal (${order.totalBox} box)",
                    value = Formatters.formatRupiah(order.totalHarga)
                )
                if (order.diskon > 0) {
                    LeaderLine(
                        label = "Voucher Diskon 5% (>=80 box)",
                        value = "-${Formatters.formatRupiah(order.diskon)}",
                        valueColor = WartegColors.OkGreen
                    )
                }
                LeaderLine(
                    label = "Nominal Bersih Tagihan",
                    value = Formatters.formatRupiah(order.nominalBayar),
                    bold = true
                )
            }

            if (proofUrl != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Bukti Pembayaran Asli",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = WartegColors.EspressoInk
                        )
                        if (!order.buktiBayarPada.isNullOrBlank()) {
                            Text(
                                text = Formatters.formatDateTimeWib(order.buktiBayarPada),
                                style = MaterialTheme.typography.labelSmall,
                                color = WartegColors.InkSoft
                            )
                        }
                    }

                    Surface(
                        onClick = { onZoomProof(proofUrl) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = WartegDimens.MinTouchTarget),
                        shape = RoundedCornerShape(WartegDimens.ControlRadius),
                        color = WartegColors.CreamBackground,
                        border = BorderStroke(1.dp, WartegColors.RuleBorder)
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            AsyncImage(
                                model = proofUrl,
                                contentDescription = "Bukti transfer pesanan ${order.kode}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(WartegDimens.ControlRadius))
                            )
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp),
                                shape = RoundedCornerShape(WartegDimens.BadgeRadius),
                                color = WartegColors.EspressoInk.copy(alpha = 0.85f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ZoomIn,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Ketuk untuk perbesar",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                NoticeBanner(
                    tone = WartegTone.WARN,
                    title = "Bukti Asli Belum Tersedia",
                    message = "Pelanggan belum mengunggah foto bukti pembayaran. Tombol Setujui Lunas dinonaktifkan sampai bukti asli diunggah."
                )
            }

            if (!order.alasanTolak.isNullOrBlank()) {
                NoticeBanner(
                    tone = WartegTone.BAD,
                    title = "Alasan Penolakan",
                    message = order.alasanTolak
                )
            }

            if (!isPaid) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WartegPrimaryButton(
                        text = if (isProcessing) "Memproses..." else "Setujui Lunas",
                        onClick = onApprove,
                        enabled = canApprove && !isProcessing,
                        loading = isProcessing,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )

                    WartegDangerButton(
                        text = "Tolak",
                        onClick = onReject,
                        enabled = !isProcessing,
                        modifier = Modifier.weight(0.75f)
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
private fun RejectReasonDialog(
    orderCode: String,
    reason: String,
    errorMessage: String?,
    isSubmitting: Boolean,
    onReasonChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = WartegColors.PaperCard,
        titleContentColor = WartegColors.EspressoInk,
        textContentColor = WartegColors.EspressoInk,
        title = {
            Text(
                text = "Tolak Bukti $orderCode",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Tuliskan alasan penolakan yang jelas agar pelanggan dapat mengunggah ulang bukti transfer yang benar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WartegColors.InkSoft
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = onReasonChange,
                    label = { Text("Alasan Penolakan") },
                    placeholder = { Text("Contoh: Nominal transfer kurang / foto buram") },
                    enabled = !isSubmitting,
                    isError = !errorMessage.isNullOrBlank(),
                    supportingText = errorMessage?.let { msg ->
                        { Text(text = msg, color = WartegColors.BadRed) }
                    },
                    minLines = 2,
                    maxLines = 4,
                    colors = wartegOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            WartegDangerButton(
                text = if (isSubmitting) "Menolak..." else "Kirim Penolakan",
                onClick = onConfirm,
                enabled = !isSubmitting,
                loading = isSubmitting
            )
        },
        dismissButton = {
            WartegSecondaryButton(
                text = "Batal",
                onClick = onDismiss,
                enabled = !isSubmitting
            )
        }
    )
}

@Composable
private fun FullScreenZoomImageDialog(
    imageUrl: String,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = newScale
                            offset = if (newScale > 1f) {
                                offset + pan
                            } else {
                                Offset.Zero
                            }
                        }
                    }
                    .clickable {
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = "Perbesaran bukti pembayaran",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(WartegDimens.ControlRadius),
                    color = Color.Black.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = "Cubit untuk zoom • Ketuk gambar untuk reset",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    onClick = onDismiss,
                    modifier = Modifier.size(WartegDimens.MinTouchTarget),
                    shape = RoundedCornerShape(WartegDimens.ControlRadius),
                    color = Color.Black.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Tutup tampilan bukti",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}
