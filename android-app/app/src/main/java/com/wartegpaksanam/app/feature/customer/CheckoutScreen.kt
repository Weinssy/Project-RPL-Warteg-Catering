package com.wartegpaksanam.app.feature.customer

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.wartegpaksanam.app.core.util.WartegConstants
import java.util.Locale

@Composable
fun CheckoutScreen(
    viewModel: CheckoutViewModel,
    onNavigateBack: () -> Unit,
    onOrderCreated: (kode: String, token: String) -> Unit,
    onAdminTrigger: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    Scaffold(
        containerColor = WartegColors.CreamBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CustomerTopAppBar(
                subtitle = "Checkout Pesanan Katering",
                onNavigateBack = onNavigateBack,
                onAdminTrigger = onAdminTrigger
            )
        },
        bottomBar = {
            if (state.cartLines.isNotEmpty()) {
                Surface(
                    color = WartegColors.PaperCard,
                    modifier = Modifier.navigationBarsPadding()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LeaderLine(
                            label = "Total Tagihan Bersih",
                            value = Formatters.formatRupiah(state.pricing.nominalBayar),
                            bold = true
                        )
                        WartegPrimaryButton(
                            text = "Buat Pesanan & Bayar QRIS",
                            onClick = { viewModel.submitOrder(onOrderCreated) },
                            loading = state.isSubmitting,
                            enabled = !state.isSubmitting &&
                                !state.isLoadingCatalog &&
                                state.hasLoadedCatalog &&
                                state.quota != null,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        if (state.isLoadingCatalog && state.cartLines.isEmpty() && state.quantities.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                LoadingView(message = "Menyinkronkan harga dan kuota terbaru...")
            }
            return@Scaffold
        }

        if (state.cartLines.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center
            ) {
                if (!state.submitError.isNullOrBlank() || (!state.hasLoadedCatalog && state.quantities.isNotEmpty())) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        NoticeBanner(
                            tone = WartegTone.BAD,
                            title = "Gagal Memuat Keranjang & Kuota",
                            message = state.submitError
                                ?: "Katalog dan kuota untuk tanggal pengambilan belum termuat."
                        )
                        WartegPrimaryButton(
                            text = "Muat Ulang",
                            onClick = { viewModel.refreshCatalogForDate(state.tanggalAmbil) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        WartegSecondaryButton(
                            text = "Kembali ke Katalog",
                            onClick = onNavigateBack,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    EmptyStateView(
                        message = "Keranjang katering masih kosong. Silakan pilih paket nasi box minimal 10 box di katalog.",
                        actionLabel = "Kembali ke Katalog",
                        onAction = onNavigateBack
                    )
                }
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!state.quotaError.isNullOrBlank()) {
                item {
                    NoticeBanner(
                        tone = WartegTone.WARN,
                        title = "Periksa Kuota & Minimal Order",
                        message = state.quotaError!!
                    )
                }
            }

            if (!state.submitError.isNullOrBlank()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        NoticeBanner(
                            tone = WartegTone.BAD,
                            title = "Tidak Dapat Melanjutkan",
                            message = state.submitError!!
                        )
                        if (!state.hasLoadedCatalog || state.quota == null) {
                            WartegSecondaryButton(
                                text = "Muat Ulang Kuota",
                                onClick = { viewModel.refreshCatalogForDate(state.tanggalAmbil) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            item {
                WartegCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Rincian Menu (${state.cartLines.size})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = WartegColors.EspressoInk
                            )
                            state.quota?.let { quota ->
                                StatusBadge(
                                    label = "Sisa kuota ${quota.sisa} box",
                                    tone = if (quota.sisa >= state.pricing.totalBox) WartegTone.OK else WartegTone.BAD
                                )
                            }
                        }

                        state.cartLines.forEachIndexed { idx, line ->
                            if (idx > 0) {
                                DashedDivider()
                            }
                            CheckoutCartLineRow(
                                line = line,
                                maxAllowed = run {
                                    if (!line.tersediaHariIni) 0
                                    else if (line.isBox) {
                                        val otherBoxes = maxOf(0, state.pricing.totalBox - line.jumlah)
                                        minOf(line.sisaStokHariIni, maxOf(0, state.sisaKuota - otherBoxes))
                                    } else {
                                        line.sisaStokHariIni
                                    }
                                },
                                onDecrement = { viewModel.decrementItem(line.menuId) },
                                onIncrement = { viewModel.incrementItem(line.menuId) },
                                onRemove = { viewModel.removeItem(line.menuId) }
                            )
                        }
                    }
                }
            }

            item {
                WartegCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Ringkasan Tagihan",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = WartegColors.EspressoInk
                        )
                        LeaderLine(
                            label = "Total Box Utama",
                            value = "${state.pricing.totalBox} box"
                        )
                        if (state.pricing.totalPorsi > 0) {
                            LeaderLine(
                                label = "Tambahan Lauk & Sayur",
                                value = "${state.pricing.totalPorsi} porsi"
                            )
                        }
                        LeaderLine(
                            label = "Subtotal",
                            value = Formatters.formatRupiah(state.pricing.subtotal)
                        )
                        if (state.pricing.diskon > 0) {
                            LeaderLine(
                                label = "Diskon 5% (>= ${WartegConstants.MIN_BOX_DISKON} box)",
                                value = "-${Formatters.formatRupiah(state.pricing.diskon)}",
                                valueColor = WartegColors.OkGreen
                            )
                        }
                        DashedDivider()
                        LeaderLine(
                            label = "Total Tagihan Bersih",
                            value = Formatters.formatRupiah(state.pricing.nominalBayar),
                            bold = true
                        )
                    }
                }
            }

            item {
                WartegCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Data Pemesan & Jadwal Ambil",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = WartegColors.EspressoInk
                        )

                        OutlinedTextField(
                            value = state.namaPelanggan,
                            onValueChange = viewModel::onNamaChange,
                            label = { Text("Nama Lengkap Pemesan") },
                            placeholder = { Text("Contoh: Budi Santoso") },
                            isError = !state.namaError.isNullOrBlank(),
                            supportingText = {
                                Text(state.namaError ?: "Minimal 2 huruf, tidak boleh mengandung angka.")
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Next
                            ),
                            colors = checkoutFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = state.noWa,
                            onValueChange = viewModel::onNoWaChange,
                            label = { Text("Nomor WhatsApp Aktif") },
                            placeholder = { Text("Contoh: 081234567890") },
                            isError = !state.waError.isNullOrBlank(),
                            supportingText = {
                                Text(state.waError ?: "10–15 digit angka untuk konfirmasi & cek status.")
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Next
                            ),
                            colors = checkoutFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Tanggal Pengambilan (H+1 s.d. H+30)",
                                style = MaterialTheme.typography.labelLarge,
                                color = WartegColors.EspressoInk
                            )
                            Surface(
                                onClick = { showDatePicker = true },
                                shape = RoundedCornerShape(WartegDimens.ControlRadius),
                                color = WartegColors.CreamBackground,
                                border = BorderStroke(
                                    1.dp,
                                    if (!state.dateError.isNullOrBlank()) WartegColors.BadRed else WartegColors.RuleBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = WartegDimens.MinTouchTarget)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = Formatters.formatTanggalIndo(state.tanggalAmbil),
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = WartegColors.EspressoInk
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.CalendarMonth,
                                        contentDescription = "Ubah tanggal",
                                        tint = WartegColors.TerracottaAccent
                                    )
                                }
                            }
                            if (!state.dateError.isNullOrBlank()) {
                                Text(
                                    text = state.dateError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WartegColors.BadRed
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AccessTime,
                                    contentDescription = null,
                                    tint = WartegColors.InkSoft,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Jam Pengambilan (${WartegConstants.JAM_BUKA} – ${WartegConstants.JAM_TUTUP} WIB)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = WartegColors.EspressoInk
                                )
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(CustomerCartEngine.PICKUP_TIME_OPTIONS) { jam ->
                                    val selected = state.jamAmbil == jam
                                    Surface(
                                        onClick = { viewModel.onTimeSelected(jam) },
                                        shape = RoundedCornerShape(WartegDimens.ControlRadius),
                                        color = if (selected) WartegColors.TerracottaAccent else WartegColors.CreamBackground,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) WartegColors.TerracottaAccent else WartegColors.RuleBorder
                                        ),
                                        modifier = Modifier.defaultMinSize(
                                            minWidth = WartegDimens.MinTouchTarget,
                                            minHeight = WartegDimens.MinTouchTarget
                                        )
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "$jam WIB",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (selected) Color.White else WartegColors.EspressoInk,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            if (!state.timeError.isNullOrBlank()) {
                                Text(
                                    text = state.timeError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WartegColors.BadRed
                                )
                            }
                        }

                        OutlinedTextField(
                            value = state.catatan,
                            onValueChange = viewModel::onCatatanChange,
                            label = { Text("Catatan Tambahan (Opsional)") },
                            placeholder = { Text("Contoh: sambal dipisah, tidak pedas") },
                            minLines = 2,
                            maxLines = 4,
                            colors = checkoutFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                NoticeBanner(
                    tone = WartegTone.NEUTRAL,
                    title = "Pengambilan Mandiri di Warteg",
                    message = "Pesanan diambil sendiri di ${WartegConstants.ALAMAT}. Nota fisik asli akan diserahkan saat pengambilan."
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = WartegColors.InkSoft,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = WartegConstants.LOKASI_AMBIL,
                        style = MaterialTheme.typography.bodySmall,
                        color = WartegColors.InkSoft
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        PickupDatePickerDialog(
            selectedIsoDate = state.tanggalAmbil,
            onDateSelected = viewModel::onDateSelected,
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
private fun CheckoutCartLineRow(
    line: CustomerCartLine,
    maxAllowed: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onRemove: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = line.nama,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = WartegColors.EspressoInk
                )
                Text(
                    text = "${Formatters.formatRupiah(line.harga)} / ${line.unit} • ${line.kategori.uppercase(Locale.ROOT)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = WartegColors.InkSoft
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(WartegDimens.MinTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Hapus ${line.nama}",
                    tint = WartegColors.BadRed
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuantityStepper(
                qty = line.jumlah,
                onDecrement = onDecrement,
                onIncrement = onIncrement,
                min = 1,
                max = maxAllowed
            )
            Text(
                text = Formatters.formatRupiah(line.subtotal),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = WartegColors.EspressoInk
            )
        }
    }
}

@Composable
private fun checkoutFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = WartegColors.CreamBackground,
    unfocusedContainerColor = WartegColors.CreamBackground,
    focusedBorderColor = WartegColors.TerracottaAccent,
    unfocusedBorderColor = WartegColors.RuleBorder,
    errorBorderColor = WartegColors.BadRed
)
