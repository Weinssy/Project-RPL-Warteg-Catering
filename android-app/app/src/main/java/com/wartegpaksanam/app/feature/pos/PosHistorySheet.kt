package com.wartegpaksanam.app.feature.pos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wartegpaksanam.app.core.designsystem.DashedDivider
import com.wartegpaksanam.app.core.designsystem.EmptyStateView
import com.wartegpaksanam.app.core.designsystem.LeaderLine
import com.wartegpaksanam.app.core.designsystem.LoadingView
import com.wartegpaksanam.app.core.designsystem.StatusBadge
import com.wartegpaksanam.app.core.designsystem.WartegCard
import com.wartegpaksanam.app.core.designsystem.WartegColors
import com.wartegpaksanam.app.core.designsystem.WartegDimens
import com.wartegpaksanam.app.core.designsystem.WartegTone
import com.wartegpaksanam.app.core.util.Formatters
import com.wartegpaksanam.app.data.model.PosSummaryDto
import com.wartegpaksanam.app.data.model.PosTransactionDto

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosHistorySheet(
    todayIso: String,
    summary: PosSummaryDto,
    transactions: List<PosTransactionDto>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onSelectTransaction: (PosTransactionDto) -> Unit,
    onDismiss: () -> Unit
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
                .heightIn(max = 640.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Riwayat Fast POS Hari Ini",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = WartegColors.EspressoInk
                    )
                    Text(
                        text = Formatters.formatTanggalIndo(todayIso),
                        style = MaterialTheme.typography.bodySmall,
                        color = WartegColors.InkSoft
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !isLoading,
                    modifier = Modifier.size(WartegDimens.MinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Muat ulang riwayat POS",
                        tint = WartegColors.EspressoInk
                    )
                }
            }

            WartegCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = WartegColors.PaperCard,
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LeaderLine(
                        label = "Jumlah Transaksi",
                        value = "${summary.jumlahTransaksi} struk",
                        bold = true
                    )
                    LeaderLine(
                        label = "Omzet Tunai",
                        value = Formatters.formatRupiah(summary.omzetTunai)
                    )
                    LeaderLine(
                        label = "Omzet QRIS",
                        value = Formatters.formatRupiah(summary.omzetQris)
                    )
                    DashedDivider()
                    LeaderLine(
                        label = "Total Omzet POS",
                        value = Formatters.formatRupiah(summary.totalOmzet),
                        bold = true,
                        valueColor = WartegColors.TerracottaAccent
                    )
                }
            }

            if (isLoading && transactions.isEmpty()) {
                LoadingView(message = "Memuat riwayat transaksi POS...")
            } else if (transactions.isEmpty()) {
                EmptyStateView(
                    message = "Belum ada transaksi Fast POS hari ini.",
                    actionLabel = "Muat Ulang",
                    onAction = onRefresh
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(transactions, key = { it.id }) { tx ->
                        PosHistoryTransactionCard(
                            transaction = tx,
                            onClick = { onSelectTransaction(tx) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PosHistoryTransactionCard(
    transaction: PosTransactionDto,
    onClick: () -> Unit
) {
    val isQris = transaction.metodeBayar.equals("qris", ignoreCase = true)
    val tipeLabel = if (transaction.tipePesanan.equals("dine_in", ignoreCase = true)) {
        "Makan di Tempat"
    } else {
        "Bungkus"
    }
    val itemPreview = if (transaction.items.isEmpty()) {
        "${transaction.totalItem} item"
    } else {
        transaction.items.joinToString(", ") { "${it.namaMenu} x${it.jumlah}" }
    }

    WartegCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                        contentDescription = null,
                        tint = WartegColors.TerracottaAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = transaction.kodeStruk,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = WartegColors.EspressoInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(
                        label = if (isQris) "QRIS" else "Tunai",
                        tone = if (isQris) WartegTone.OK else WartegTone.NEUTRAL
                    )
                    StatusBadge(
                        label = tipeLabel,
                        tone = WartegTone.WARN
                    )
                }
            }

            Text(
                text = itemPreview,
                style = MaterialTheme.typography.bodySmall,
                color = WartegColors.InkSoft,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = Formatters.formatDateTimeWib(transaction.dibuatPada),
                    style = MaterialTheme.typography.labelSmall,
                    color = WartegColors.InkSoft
                )
                Text(
                    text = Formatters.formatRupiah(transaction.totalHarga),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = WartegColors.TerracottaAccent
                )
            }
        }
    }
}
