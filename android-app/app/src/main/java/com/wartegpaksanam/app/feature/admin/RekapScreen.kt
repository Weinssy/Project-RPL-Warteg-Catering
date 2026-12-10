package com.wartegpaksanam.app.feature.admin

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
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
import com.wartegpaksanam.app.core.designsystem.WartegDimens
import com.wartegpaksanam.app.core.designsystem.WartegSecondaryButton
import com.wartegpaksanam.app.core.designsystem.WartegTone
import com.wartegpaksanam.app.core.util.Formatters
import com.wartegpaksanam.app.core.util.WhatsAppHelper
import com.wartegpaksanam.app.data.model.AdminUserDto
import com.wartegpaksanam.app.data.model.MenuRecapItemDto
import com.wartegpaksanam.app.data.model.OrderWithDetailsDto
import com.wartegpaksanam.app.data.model.PosSummaryDto
import com.wartegpaksanam.app.data.model.PosTransactionDto
import com.wartegpaksanam.app.data.model.RecapCalendarDayDto
import com.wartegpaksanam.app.data.model.RecapResponseDto
import com.wartegpaksanam.app.data.model.toWaOrderPayload
import com.wartegpaksanam.app.navigation.WartegRoutes
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MONTH_HEADER_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("id-ID"))

@Composable
fun RekapScreen(
    viewModel: RekapViewModel,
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

    AdminShellScaffold(
        title = "Rekap & Kalender",
        subtitle = "Kebutuhan masak katering & omzet POS",
        currentRoute = WartegRoutes.ADMIN_REKAP,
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
                    contentDescription = "Muat ulang rekap",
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
            RekapSegmentBar(
                selected = state.selectedSegment,
                onSelect = viewModel::selectSegment
            )

            if (state.isLoading && state.recap == null && state.posTransactions == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    LoadingView(message = "Memuat data rekap...")
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        DateAndMonthSelectorCard(
                            tanggal = state.tanggal,
                            todayDate = state.todayDate,
                            onPickDate = { showDatePicker = true },
                            onSelectToday = { viewModel.selectDate(state.todayDate) }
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

                    when (state.selectedSegment) {
                        RekapSegment.KATERING -> {
                            item {
                                MonthlyCalendarCard(
                                    bulan = state.bulan,
                                    selectedDate = state.tanggal,
                                    todayDate = state.todayDate,
                                    kapasitasHarian = state.recap?.kapasitasHarian ?: 120,
                                    calendarMap = state.recap?.calendar.orEmpty(),
                                    onShiftMonth = viewModel::shiftMonth,
                                    onSelectDate = viewModel::selectDate
                                )
                            }

                            state.recap?.let { recap ->
                                item {
                                    CateringSummaryCard(recap = recap)
                                }

                                item {
                                    MenuProductionCard(menuRecap = recap.menuRecap)
                                }

                                item {
                                    Text(
                                        text = "Pesanan Katering (${recap.orders.size})",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = WartegColors.EspressoInk
                                    )
                                }

                                if (recap.orders.isEmpty()) {
                                    item {
                                        EmptyStateView(
                                            message = "Tidak ada pesanan katering pada tanggal ${Formatters.formatTanggalSingkat(state.tanggal)}."
                                        )
                                    }
                                } else {
                                    items(recap.orders, key = { it.id }) { order ->
                                        RecapCateringOrderCard(
                                            order = order,
                                            onOpenInvoice = {
                                                val token = order.tokenNota
                                                if (!token.isNullOrBlank()) {
                                                    onOpenInvoice(order.kode, token)
                                                } else {
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar("Token nota tidak tersedia.")
                                                    }
                                                }
                                            },
                                            onNotifyWa = {
                                                val waEvent = resolveWaEventForOrder(order)
                                                if (waEvent != null) {
                                                    val url = WhatsAppHelper.buildAdminNotifyWaUrl(
                                                        order = order.toWaOrderPayload(),
                                                        event = waEvent,
                                                        alasanTolak = order.alasanTolak
                                                    )
                                                    if (!WhatsAppHelper.openWhatsAppUrl(context, url)) {
                                                        scope.launch {
                                                            snackbarHostState.showSnackbar("Aplikasi WhatsApp tidak ditemukan.")
                                                        }
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        RekapSegment.POS -> {
                            val summary = state.posTransactions?.summary
                                ?: state.recap?.posSummary
                                ?: PosSummaryDto()
                            val transactions = state.posTransactions?.transactions.orEmpty()

                            item {
                                PosSummaryRecapCard(
                                    tanggal = state.tanggal,
                                    summary = summary
                                )
                            }

                            item {
                                Text(
                                    text = "Transaksi Kasir POS (${transactions.size})",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = WartegColors.EspressoInk
                                )
                            }

                            if (transactions.isEmpty()) {
                                item {
                                    EmptyStateView(
                                        message = "Belum ada transaksi Fast POS pada tanggal ${Formatters.formatTanggalSingkat(state.tanggal)}."
                                    )
                                }
                            } else {
                                items(transactions, key = { it.id }) { tx ->
                                    PosTransactionRecapCard(tx = tx)
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(12.dp)) }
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
}

@Composable
private fun RekapSegmentBar(
    selected: RekapSegment,
    onSelect: (RekapSegment) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RekapSegment.entries.forEach { segment ->
            val active = selected == segment
            Surface(
                onClick = { onSelect(segment) },
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = WartegDimens.MinTouchTarget),
                shape = RoundedCornerShape(WartegDimens.ControlRadius),
                color = if (active) WartegColors.EspressoInk else WartegColors.PaperCard,
                contentColor = if (active) WartegColors.CreamBackground else WartegColors.EspressoInk,
                border = BorderStroke(
                    1.dp,
                    if (active) WartegColors.EspressoInk else WartegColors.RuleBorder
                )
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = segment.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DateAndMonthSelectorCard(
    tanggal: String,
    todayDate: String,
    onPickDate: () -> Unit,
    onSelectToday: () -> Unit
) {
    WartegCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Tanggal Terpilih: ${Formatters.formatTanggalIndo(tanggal)}",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = WartegColors.EspressoInk
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WartegSecondaryButton(
                    text = "Pilih Tanggal",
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
                WartegSecondaryButton(
                    text = "Hari Ini",
                    onClick = onSelectToday,
                    enabled = tanggal != todayDate,
                    modifier = Modifier.weight(0.75f)
                )
            }
        }
    }
}

@Composable
private fun MonthlyCalendarCard(
    bulan: String,
    selectedDate: String,
    todayDate: String,
    kapasitasHarian: Int,
    calendarMap: Map<String, RecapCalendarDayDto>,
    onShiftMonth: (Long) -> Unit,
    onSelectDate: (String) -> Unit
) {
    val ym = remember(bulan) {
        runCatching { YearMonth.parse(bulan) }.getOrElse { YearMonth.now() }
    }
    val monthTitle = remember(ym) { ym.format(MONTH_HEADER_FORMATTER) }
    val cells = remember(ym) {
        val firstDayOfWeekOffset = ym.atDay(1).dayOfWeek.value % 7 // Sun=0..Sat=6
        val daysInMonth = ym.lengthOfMonth()
        buildList {
            repeat(firstDayOfWeekOffset) { add(null) }
            for (d in 1..daysInMonth) {
                add(ym.atDay(d))
            }
        }
    }

    WartegCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onShiftMonth(-1L) },
                    modifier = Modifier.size(WartegDimens.MinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChevronLeft,
                        contentDescription = "Bulan sebelumnya",
                        tint = WartegColors.EspressoInk
                    )
                }

                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = WartegColors.EspressoInk
                )

                IconButton(
                    onClick = { onShiftMonth(1L) },
                    modifier = Modifier.size(WartegDimens.MinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = "Bulan berikutnya",
                        tint = WartegColors.EspressoInk
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab").forEach { dayName ->
                    Text(
                        text = dayName,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = WartegColors.InkSoft,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            cells.chunked(7).forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (idx in 0 until 7) {
                        val date = week.getOrNull(idx)
                        if (date == null) {
                            Spacer(modifier = Modifier.weight(1f))
                        } else {
                            val iso = date.toString()
                            val boxes = calendarMap[iso]?.totalBox ?: 0
                            val isSelected = iso == selectedDate
                            val isToday = iso == todayDate
                            val ratio = if (kapasitasHarian > 0) boxes.toFloat() / kapasitasHarian else 0f

                            val boxBadgeBg = when {
                                boxes == 0 -> WartegColors.CreamBackground
                                ratio >= 0.9f -> WartegColors.BadRedBg
                                ratio >= 0.5f -> WartegColors.WarnAmberBg
                                else -> WartegColors.OkGreenBg
                            }
                            val boxBadgeText = when {
                                boxes == 0 -> WartegColors.InkSoft
                                ratio >= 0.9f -> WartegColors.BadRed
                                ratio >= 0.5f -> WartegColors.WarnAmber
                                else -> WartegColors.OkGreen
                            }

                            Surface(
                                onClick = { onSelectDate(iso) },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = WartegDimens.MinTouchTarget),
                                shape = RoundedCornerShape(WartegDimens.ControlRadius),
                                color = if (isSelected) WartegColors.SandSurface else WartegColors.PaperCard,
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = when {
                                        isSelected -> WartegColors.EspressoInk
                                        isToday -> WartegColors.TerracottaAccent
                                        else -> WartegColors.RuleBorder
                                    }
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (isToday) WartegColors.TerracottaAccent else WartegColors.EspressoInk
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(WartegDimens.BadgeRadius),
                                        color = boxBadgeBg
                                    ) {
                                        Text(
                                            text = boxes.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = boxBadgeText,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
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
}

@Composable
private fun CateringSummaryCard(recap: RecapResponseDto) {
    WartegCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ringkasan Katering",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = WartegColors.EspressoInk
                )
                StatusBadge(
                    label = "${recap.summary.totalBox} / ${recap.kapasitasHarian} box",
                    tone = if (recap.summary.sisaKuota <= 12) WartegTone.WARN else WartegTone.OK
                )
            }

            DashedDivider()

            LeaderLine(
                label = "Total Box Dipesan",
                value = "${recap.summary.totalBox} box"
            )
            LeaderLine(
                label = "Sisa Kuota Harian",
                value = "${recap.summary.sisaKuota} box"
            )
            LeaderLine(
                label = "Jumlah Pesanan Aktif",
                value = "${recap.summary.jumlahPesanan} pesanan"
            )
            LeaderLine(
                label = "Omzet Katering",
                value = Formatters.formatRupiah(recap.summary.totalOmzet),
                bold = true,
                valueColor = WartegColors.OkGreen
            )
        }
    }
}

@Composable
private fun MenuProductionCard(menuRecap: List<MenuRecapItemDto>) {
    WartegCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Kebutuhan Masak Dapur",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = WartegColors.EspressoInk
            )
            DashedDivider()
            if (menuRecap.isEmpty()) {
                Text(
                    text = "Belum ada kebutuhan menu untuk tanggal ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WartegColors.InkSoft
                )
            } else {
                menuRecap.forEach { item ->
                    LeaderLine(
                        label = item.namaMenu,
                        value = "${item.totalJumlah} ${item.unit} (${Formatters.formatRupiah(item.totalNominal)})"
                    )
                }
            }
        }
    }
}

@Composable
private fun RecapCateringOrderCard(
    order: OrderWithDetailsDto,
    onOpenInvoice: () -> Unit,
    onNotifyWa: () -> Unit
) {
    val payMeta = Formatters.getPaymentStatusMeta(order.statusBayar)
    val kitchenMeta = Formatters.getKitchenStatusMeta(order.status)

    WartegCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${order.kode} • ${Formatters.formatJamWib(order.jamAmbil)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = WartegColors.TerracottaAccent
                    )
                    Text(
                        text = order.namaPelanggan,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = WartegColors.EspressoInk
                    )
                    Text(
                        text = "${order.totalBox} box • ${Formatters.formatRupiah(order.nominalBayar)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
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

            val canNotifyWa = resolveWaEventForOrder(order) != null
            if (!order.tokenNota.isNullOrBlank() || canNotifyWa) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!order.tokenNota.isNullOrBlank()) {
                        WartegSecondaryButton(
                            text = "Invoice",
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
                    if (canNotifyWa) {
                        WartegSecondaryButton(
                            text = "Kabari Pelanggan (WA)",
                            onClick = onNotifyWa,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Chat,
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
    }
}

@Composable
private fun PosSummaryRecapCard(
    tanggal: String,
    summary: PosSummaryDto
) {
    WartegCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ringkasan Kasir POS",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = WartegColors.EspressoInk
                )
                StatusBadge(
                    label = Formatters.formatTanggalSingkat(tanggal),
                    tone = WartegTone.NEUTRAL
                )
            }

            Text(
                text = Formatters.formatRupiah(summary.totalOmzet),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = WartegColors.OkGreen
            )

            DashedDivider()

            LeaderLine(
                label = "Total Transaksi",
                value = "${summary.jumlahTransaksi} transaksi (${summary.totalItem} item)"
            )
            LeaderLine(
                label = "Omzet Tunai",
                value = Formatters.formatRupiah(summary.omzetTunai)
            )
            LeaderLine(
                label = "Omzet QRIS",
                value = Formatters.formatRupiah(summary.omzetQris)
            )
        }
    }
}

@Composable
private fun PosTransactionRecapCard(tx: PosTransactionDto) {
    val isQris = tx.metodeBayar.equals("qris", ignoreCase = true)
    val tipeLabel = if (tx.tipePesanan.equals("dine_in", ignoreCase = true)) {
        "Makan di Tempat"
    } else {
        "Bungkus"
    }

    WartegCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tx.kodeStruk,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = WartegColors.TerracottaAccent
                    )
                    Text(
                        text = "${Formatters.formatDateTimeWib(tx.dibuatPada)} • $tipeLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = WartegColors.InkSoft
                    )
                }
                StatusBadge(
                    label = if (isQris) "QRIS" else "Tunai",
                    tone = if (isQris) WartegTone.OK else WartegTone.NEUTRAL
                )
            }

            DashedDivider()

            tx.items.forEach { item ->
                LeaderLine(
                    label = "${item.namaMenu} x ${item.jumlah} ${item.unit}",
                    value = Formatters.formatRupiah(item.subtotal)
                )
            }

            DashedDivider()

            LeaderLine(
                label = "Total (${tx.totalItem} item)",
                value = Formatters.formatRupiah(tx.totalHarga),
                bold = true
            )
            if (!isQris) {
                LeaderLine(
                    label = "Uang Diterima / Kembalian",
                    value = "${Formatters.formatRupiah(tx.uangDiterima)} / ${Formatters.formatRupiah(tx.kembalian)}"
                )
            }
            if (!tx.catatan.isNullOrBlank()) {
                Text(
                    text = "Catatan: ${tx.catatan}",
                    style = MaterialTheme.typography.bodySmall,
                    color = WartegColors.InkSoft
                )
            }
        }
    }
}
