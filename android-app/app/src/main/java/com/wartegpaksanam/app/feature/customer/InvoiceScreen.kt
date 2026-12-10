package com.wartegpaksanam.app.feature.customer

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wartegpaksanam.app.core.designsystem.DashedDivider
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
import com.wartegpaksanam.app.core.print.ReceiptPdfPrinter
import com.wartegpaksanam.app.core.util.Formatters
import com.wartegpaksanam.app.core.util.WartegConstants
import com.wartegpaksanam.app.core.util.WhatsAppHelper
import com.wartegpaksanam.app.data.model.OrderWithDetailsDto
import com.wartegpaksanam.app.data.model.toCateringPrintData
import com.wartegpaksanam.app.data.model.toWaOrderPayload
import kotlinx.coroutines.launch

@Composable
fun InvoiceScreen(
    viewModel: InvoiceViewModel,
    onNavigateBack: () -> Unit,
    onAdminTrigger: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        containerColor = WartegColors.CreamBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CustomerTopAppBar(
                subtitle = "Nota Pesanan • ${state.kode}",
                onNavigateBack = onNavigateBack,
                onAdminTrigger = onAdminTrigger,
                trailingAction = {
                    IconButton(
                        onClick = { viewModel.loadInvoice() },
                        modifier = Modifier.size(WartegDimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Segarkan nota",
                            tint = WartegColors.EspressoInk
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        if (state.isLoading && state.order == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                LoadingView(message = "Memuat nota pesanan...")
            }
            return@Scaffold
        }

        val order = state.order
        if (order == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NoticeBanner(
                    tone = WartegTone.BAD,
                    title = "Nota Tidak Dapat Dimuat",
                    message = state.errorMessage ?: "Data pesanan tidak ditemukan."
                )
                WartegPrimaryButton(
                    text = "Muat Ulang",
                    onClick = { viewModel.loadInvoice() },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            return@Scaffold
        }

        val paymentMeta = Formatters.getPaymentStatusMeta(order.statusBayar)
        val kitchenMeta = Formatters.getKitchenStatusMeta(order.status)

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
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = WartegConstants.NAMA_WARTEG,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = WartegColors.EspressoInk
                                )
                                Text(
                                    text = WartegConstants.ALAMAT,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WartegColors.InkSoft
                                )
                                Text(
                                    text = "Telp/WA: ${WartegConstants.TELEPON_DISPLAY}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WartegColors.InkSoft
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "KODE NOTA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WartegColors.InkSoft
                                )
                                Text(
                                    text = order.kode,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = WartegColors.TerracottaAccent
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusBadge(label = paymentMeta.label, tone = paymentMeta.tone)
                            StatusBadge(label = kitchenMeta.label, tone = kitchenMeta.tone)
                        }

                        DashedDivider()

                        LeaderLine(label = "Pemesan", value = order.namaPelanggan)
                        LeaderLine(label = "No. WhatsApp", value = order.noWa)
                        LeaderLine(
                            label = "Tanggal Ambil",
                            value = Formatters.formatTanggalIndo(order.tanggalAmbil)
                        )
                        LeaderLine(
                            label = "Jam Ambil",
                            value = Formatters.formatJamWib(order.jamAmbil)
                        )
                        LeaderLine(label = "Pengambilan", value = "Ambil Mandiri di Warteg")

                        DashedDivider()

                        Text(
                            text = "Rincian Menu",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = WartegColors.EspressoInk
                        )

                        if (order.items.isEmpty()) {
                            Text(
                                text = "Rincian menu belum tersedia.",
                                style = MaterialTheme.typography.bodySmall,
                                color = WartegColors.InkSoft
                            )
                        } else {
                            order.items.forEach { item ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    LeaderLine(
                                        label = item.namaMenu ?: "Menu #${item.menuId}",
                                        value = Formatters.formatRupiah(item.subtotal),
                                        bold = true
                                    )
                                    Text(
                                        text = "${item.jumlah} ${item.unit} x ${Formatters.formatRupiah(item.hargaSatuan)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WartegColors.InkSoft
                                    )
                                }
                            }
                        }

                        DashedDivider()

                        LeaderLine(label = "Total Box Utama", value = "${order.totalBox} box")
                        LeaderLine(label = "Subtotal", value = Formatters.formatRupiah(order.totalHarga))
                        if (order.diskon > 0) {
                            LeaderLine(
                                label = "Diskon 5% (>= ${WartegConstants.MIN_BOX_DISKON} box)",
                                value = "-${Formatters.formatRupiah(order.diskon)}",
                                valueColor = WartegColors.OkGreen
                            )
                        }
                        LeaderLine(
                            label = "Total Tagihan",
                            value = Formatters.formatRupiah(order.nominalBayar),
                            bold = true
                        )

                        if (!order.catatan.isNullOrBlank()) {
                            DashedDivider()
                            Text(
                                text = "Catatan: ${order.catatan}",
                                style = MaterialTheme.typography.bodySmall,
                                color = WartegColors.InkSoft
                            )
                        }

                        DashedDivider()

                        Text(
                            text = "Dibuat: ${Formatters.formatDateTimeWib(order.dibuatPada)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = WartegColors.InkSoft
                        )
                        if (!order.dibayarPada.isNullOrBlank()) {
                            Text(
                                text = "Diverifikasi lunas: ${Formatters.formatDateTimeWib(order.dibayarPada)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = WartegColors.OkGreen
                            )
                        }
                    }
                }
            }

            item {
                NoticeBanner(
                    tone = WartegTone.NEUTRAL,
                    message = "Nota fisik asli diserahkan langsung saat pengambilan pesanan di ${WartegConstants.ALAMAT}."
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    WartegPrimaryButton(
                        text = "Cetak / Simpan PDF",
                        onClick = {
                            val html = ReceiptPdfPrinter.buildCateringInvoiceHtml(order.toCateringPrintData())
                            ReceiptPdfPrinter.printHtmlDocument(
                                context = context,
                                jobName = "Invoice-${order.kode}",
                                htmlContent = html
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Print,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WartegSecondaryButton(
                            text = "Bagikan",
                            onClick = {
                                val shareText = buildShareInvoiceText(order)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Invoice Katering ${order.kode}")
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(intent, "Bagikan Nota Pesanan"))
                                }.onFailure {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Tidak ada aplikasi untuk membagikan teks.")
                                    }
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )

                        WartegSecondaryButton(
                            text = "WhatsApp",
                            onClick = {
                                val url = WhatsAppHelper.buildCustomerConfirmWaUrl(order.toWaOrderPayload())
                                val ok = WhatsAppHelper.openWhatsAppUrl(context, url)
                                if (!ok) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Tidak dapat membuka WhatsApp.")
                                    }
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Chat,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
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

private fun buildShareInvoiceText(order: OrderWithDetailsDto): String {
    val paymentLabel = Formatters.getPaymentStatusMeta(order.statusBayar).label
    val kitchenLabel = Formatters.getKitchenStatusMeta(order.status).label
    return buildString {
        appendLine("NOTA PESANAN ${WartegConstants.NAMA_WARTEG}")
        appendLine("Kode: ${order.kode}")
        appendLine("Pemesan: ${order.namaPelanggan} (${order.noWa})")
        appendLine("Jadwal Ambil: ${Formatters.formatTanggalIndo(order.tanggalAmbil)}, ${Formatters.formatJamWib(order.jamAmbil)}")
        appendLine("Status Bayar: $paymentLabel | Dapur: $kitchenLabel")
        appendLine()
        order.items.forEach { item ->
            val nama = item.namaMenu ?: "Menu #${item.menuId}"
            appendLine("- $nama x ${item.jumlah} ${item.unit} = ${Formatters.formatRupiah(item.subtotal)}")
        }
        appendLine()
        appendLine("Total Box: ${order.totalBox} box")
        if (order.diskon > 0) {
            appendLine("Diskon 5%: -${Formatters.formatRupiah(order.diskon)}")
        }
        appendLine("Total Tagihan: ${Formatters.formatRupiah(order.nominalBayar)}")
        appendLine("Lokasi: ${WartegConstants.LOKASI_AMBIL}")
    }
}
