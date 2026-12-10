package com.wartegpaksanam.app.feature.admin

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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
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
import com.wartegpaksanam.app.core.designsystem.WartegPrimaryButton
import com.wartegpaksanam.app.core.designsystem.WartegSecondaryButton
import com.wartegpaksanam.app.core.designsystem.WartegTone
import com.wartegpaksanam.app.core.util.Formatters
import com.wartegpaksanam.app.data.model.AdminUserDto
import com.wartegpaksanam.app.data.model.DashboardResponseDto
import com.wartegpaksanam.app.data.model.OrderWithDetailsDto
import com.wartegpaksanam.app.data.model.PosSummaryDto
import com.wartegpaksanam.app.navigation.WartegRoutes

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    currentAdmin: AdminUserDto?,
    isLoggingOut: Boolean,
    onNavigateRoute: (String) -> Unit,
    onBackToCustomer: () -> Unit,
    onLogout: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    AdminShellScaffold(
        title = "Dashboard Operasional",
        currentRoute = WartegRoutes.ADMIN_DASHBOARD,
        currentAdmin = currentAdmin,
        isLoggingOut = isLoggingOut,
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
                    contentDescription = "Muat ulang dashboard",
                    tint = WartegColors.EspressoInk
                )
            }
        }
    ) { innerPadding ->
        if (state.isLoading && state.dashboard == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                LoadingView(message = "Memuat ringkasan operasional...")
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    WartegCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Tanggal Pantauan Katering",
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

                state.dashboard?.let { dash ->
                    item {
                        QuotaSummaryCard(dashboard = dash)
                    }

                    item {
                        OperationalCountersRow(
                            dashboard = dash,
                            onOpenVerifikasi = { onNavigateRoute(WartegRoutes.ADMIN_VERIFIKASI) },
                            onOpenMenuHarian = { onNavigateRoute(WartegRoutes.ADMIN_MENU_HARIAN) }
                        )
                    }
                }

                item {
                    PosTodaySummaryCard(
                        todayDate = state.todayDate,
                        posSummary = state.posSummary,
                        errorMessage = state.posSummaryError,
                        onOpenPos = { onNavigateRoute(WartegRoutes.ADMIN_POS) },
                        onOpenRekap = { onNavigateRoute(WartegRoutes.ADMIN_REKAP) }
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pesanan Katering Terbaru",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = WartegColors.EspressoInk
                        )
                        TextButton(
                            onClick = { onNavigateRoute(WartegRoutes.ADMIN_PEMESAN) },
                            modifier = Modifier.defaultMinSize(minHeight = WartegDimens.MinTouchTarget)
                        ) {
                            Text(
                                text = "Lihat Semua",
                                color = WartegColors.TerracottaAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                val recentOrders = state.dashboard?.recentOrders.orEmpty()
                if (recentOrders.isEmpty()) {
                    item {
                        EmptyStateView(
                            message = "Belum ada pesanan katering masuk.",
                            actionLabel = "Muat Ulang",
                            onAction = viewModel::refresh
                        )
                    }
                } else {
                    items(recentOrders, key = { it.id }) { order ->
                        RecentOrderRowCard(
                            order = order,
                            onClick = {
                                if (order.statusBayar == "menunggu_verifikasi") {
                                    onNavigateRoute(WartegRoutes.ADMIN_VERIFIKASI)
                                } else {
                                    onNavigateRoute(WartegRoutes.ADMIN_PEMESAN)
                                }
                            }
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
}

@Composable
private fun QuotaSummaryCard(dashboard: DashboardResponseDto) {
    val stats = dashboard.stats
    val progress = if (stats.kapasitasHarian > 0) {
        (stats.boxDipesan.toFloat() / stats.kapasitasHarian.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val quotaTone = when {
        stats.persenKuota >= 90 -> WartegTone.BAD
        stats.persenKuota >= 70 -> WartegTone.WARN
        else -> WartegTone.OK
    }

    WartegCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kuota Dapur (${Formatters.formatTanggalSingkat(dashboard.tanggal)})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = WartegColors.EspressoInk
                )
                StatusBadge(
                    label = "Sisa ${stats.sisaKuota} box",
                    tone = quotaTone
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "${stats.boxDipesan} box",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = WartegColors.EspressoInk
                )
                Text(
                    text = "dari ${stats.kapasitasHarian} box (${stats.persenKuota}%)",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = WartegColors.InkSoft
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(WartegDimens.ControlRadius)),
                color = if (stats.persenKuota >= 90) WartegColors.BadRed else WartegColors.TerracottaAccent,
                trackColor = WartegColors.SandSurface
            )
        }
    }
}

@Composable
private fun OperationalCountersRow(
    dashboard: DashboardResponseDto,
    onOpenVerifikasi: () -> Unit,
    onOpenMenuHarian: () -> Unit
) {
    val stats = dashboard.stats
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        WartegCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Antrean Verifikasi Bayar",
                        style = MaterialTheme.typography.labelLarge,
                        color = WartegColors.InkSoft
                    )
                    Text(
                        text = "${stats.menungguVerifikasi} pesanan",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (stats.menungguVerifikasi > 0) WartegColors.TerracottaAccent else WartegColors.EspressoInk
                    )
                }
                WartegPrimaryButton(
                    text = "Buka Antrean",
                    onClick = onOpenVerifikasi
                )
            }
        }

        WartegCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Stok & Menu Aktif",
                        style = MaterialTheme.typography.labelLarge,
                        color = WartegColors.InkSoft
                    )
                    Text(
                        text = "${stats.menuAktifCount} menu aktif",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = WartegColors.EspressoInk
                    )
                    Text(
                        text = "Total sisa stok: ${stats.totalStokAktif} porsi/box",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = WartegColors.InkSoft
                    )
                }
                WartegSecondaryButton(
                    text = "Kelola Menu",
                    onClick = onOpenMenuHarian
                )
            }
        }
    }
}

@Composable
private fun PosTodaySummaryCard(
    todayDate: String,
    posSummary: PosSummaryDto?,
    errorMessage: String?,
    onOpenPos: () -> Unit,
    onOpenRekap: () -> Unit
) {
    WartegCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = WartegColors.PaperCard
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PointOfSale,
                        contentDescription = null,
                        tint = WartegColors.TerracottaAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Omzet Fast POS Hari Ini",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = WartegColors.EspressoInk
                    )
                }
                StatusBadge(
                    label = Formatters.formatTanggalSingkat(todayDate),
                    tone = WartegTone.NEUTRAL
                )
            }

            if (posSummary != null) {
                Text(
                    text = Formatters.formatRupiah(posSummary.totalOmzet),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = WartegColors.OkGreen
                )

                DashedDivider()

                LeaderLine(
                    label = "Jumlah Transaksi POS",
                    value = "${posSummary.jumlahTransaksi} transaksi (${posSummary.totalItem} item)"
                )
                LeaderLine(
                    label = "Omzet Tunai",
                    value = Formatters.formatRupiah(posSummary.omzetTunai)
                )
                LeaderLine(
                    label = "Omzet QRIS",
                    value = Formatters.formatRupiah(posSummary.omzetQris)
                )
            } else if (!errorMessage.isNullOrBlank()) {
                NoticeBanner(
                    tone = WartegTone.WARN,
                    message = errorMessage
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WartegPrimaryButton(
                    text = "Buka Kasir POS",
                    onClick = onOpenPos,
                    modifier = Modifier.weight(1f)
                )
                WartegSecondaryButton(
                    text = "Lihat Rekap",
                    onClick = onOpenRekap,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun RecentOrderRowCard(
    order: OrderWithDetailsDto,
    onClick: () -> Unit
) {
    val payMeta = Formatters.getPaymentStatusMeta(order.statusBayar)
    val kitchenMeta = Formatters.getKitchenStatusMeta(order.status)

    WartegCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = order.kode,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = WartegColors.TerracottaAccent
                    )
                    Text(
                        text = order.namaPelanggan,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = WartegColors.EspressoInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = Formatters.formatRupiah(order.nominalBayar),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = WartegColors.EspressoInk
                )
            }

            Text(
                text = "${order.totalBox} box • Ambil ${Formatters.formatTanggalSingkat(order.tanggalAmbil)}, ${Formatters.formatJamWib(order.jamAmbil)}",
                style = MaterialTheme.typography.bodySmall,
                color = WartegColors.InkSoft
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusBadge(label = payMeta.label, tone = payMeta.tone)
                StatusBadge(label = kitchenMeta.label, tone = kitchenMeta.tone)
            }
        }
    }
}
