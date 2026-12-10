package com.wartegpaksanam.app.feature.pos

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.wartegpaksanam.app.core.designsystem.DashedDivider
import com.wartegpaksanam.app.core.designsystem.LeaderLine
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
import com.wartegpaksanam.app.data.model.PosTransactionDto
import com.wartegpaksanam.app.data.model.toPosPrintData
import com.wartegpaksanam.app.data.model.toPosSharePayload

@Composable
fun PosStrukDialog(
    transaction: PosTransactionDto,
    onDismiss: () -> Unit,
    onNewTransaction: () -> Unit,
    onShareFailed: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val isQris = transaction.metodeBayar.equals("qris", ignoreCase = true)
    val tipeLabel = if (transaction.tipePesanan.equals("dine_in", ignoreCase = true)) {
        "Makan di Tempat"
    } else {
        "Bungkus"
    }
    val metodeLabel = if (isQris) "QRIS" else "Tunai"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 460.dp)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(WartegDimens.CardRadius),
            color = WartegColors.CreamBackground,
            border = BorderStroke(1.dp, WartegColors.RuleBorder)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadge(label = "LUNAS", tone = WartegTone.OK)
                        Text(
                            text = "Struk Kasir Harian",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = WartegColors.EspressoInk
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(WartegDimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Tutup struk",
                            tint = WartegColors.EspressoInk
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    WartegCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = WartegConstants.NAMA_WARTEG,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = WartegColors.EspressoInk,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = WartegConstants.ALAMAT,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WartegColors.InkSoft,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Telp/WA: ${WartegConstants.TELEPON_DISPLAY}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WartegColors.InkSoft,
                                    textAlign = TextAlign.Center
                                )
                            }

                            DashedDivider()

                            LeaderLine(
                                label = "No. Struk",
                                value = transaction.kodeStruk,
                                bold = true
                            )
                            LeaderLine(
                                label = "Waktu",
                                value = Formatters.formatDateTimeWib(transaction.dibuatPada)
                            )
                            LeaderLine(
                                label = "Tipe Pesanan",
                                value = tipeLabel
                            )
                            LeaderLine(
                                label = "Metode Bayar",
                                value = metodeLabel,
                                valueColor = if (isQris) WartegColors.OkGreen else WartegColors.EspressoInk
                            )

                            DashedDivider()

                            if (transaction.items.isEmpty()) {
                                Text(
                                    text = "Rincian item tidak tersedia.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WartegColors.InkSoft
                                )
                            } else {
                                transaction.items.forEach { item ->
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        LeaderLine(
                                            label = item.namaMenu,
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

                            LeaderLine(
                                label = "Total Item",
                                value = "${transaction.totalItem} item"
                            )
                            LeaderLine(
                                label = "Total Bayar",
                                value = Formatters.formatRupiah(transaction.totalHarga),
                                bold = true,
                                valueColor = WartegColors.TerracottaAccent
                            )

                            if (!isQris) {
                                LeaderLine(
                                    label = "Uang Diterima",
                                    value = Formatters.formatRupiah(transaction.uangDiterima)
                                )
                                LeaderLine(
                                    label = "Kembalian",
                                    value = Formatters.formatRupiah(transaction.kembalian),
                                    bold = true,
                                    valueColor = WartegColors.OkGreen
                                )
                            } else {
                                LeaderLine(
                                    label = "Kembalian",
                                    value = Formatters.formatRupiah(0),
                                    valueColor = WartegColors.OkGreen
                                )
                            }

                            if (!transaction.catatan.isNullOrBlank()) {
                                DashedDivider()
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "Catatan: ${transaction.catatan}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WartegColors.InkSoft
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        WartegSecondaryButton(
                            text = "Cetak / Simpan PDF",
                            onClick = {
                                val html = ReceiptPdfPrinter.buildPosReceiptHtml(transaction.toPosPrintData())
                                ReceiptPdfPrinter.printHtmlDocument(
                                    context = context,
                                    jobName = "Struk-${transaction.kodeStruk}",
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

                        WartegSecondaryButton(
                            text = "Bagikan WhatsApp",
                            onClick = {
                                val shareText = WhatsAppHelper.buildPosShareText(transaction.toPosSharePayload())
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Struk ${transaction.kodeStruk}")
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                runCatching {
                                    context.startActivity(
                                        Intent.createChooser(intent, "Bagikan Struk Fast POS")
                                    )
                                }.onFailure {
                                    onShareFailed("Tidak ada aplikasi untuk membagikan struk.")
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Chat,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        WartegPrimaryButton(
                            text = "Transaksi Baru",
                            onClick = onNewTransaction,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.AddShoppingCart,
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
    }
}
