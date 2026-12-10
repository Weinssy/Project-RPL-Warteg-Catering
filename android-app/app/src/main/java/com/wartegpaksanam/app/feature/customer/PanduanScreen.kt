package com.wartegpaksanam.app.feature.customer

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wartegpaksanam.app.BuildConfig
import com.wartegpaksanam.app.core.designsystem.DashedDivider
import com.wartegpaksanam.app.core.designsystem.LeaderLine
import com.wartegpaksanam.app.core.designsystem.WartegCard
import com.wartegpaksanam.app.core.designsystem.WartegColors
import com.wartegpaksanam.app.core.designsystem.WartegDimens
import com.wartegpaksanam.app.core.designsystem.WartegPrimaryButton
import com.wartegpaksanam.app.core.designsystem.WartegSecondaryButton
import com.wartegpaksanam.app.core.util.WartegConstants
import com.wartegpaksanam.app.core.util.WhatsAppHelper
import com.wartegpaksanam.app.navigation.WartegRoutes
import kotlinx.coroutines.launch

private data class GuideStep(
    val number: String,
    val title: String,
    val description: String
)

private val PANDUAN_STEPS = listOf(
    GuideStep(
        number = "1",
        title = "Pilih Tanggal & Menu Katering",
        description = "Pilih tanggal pengambilan minimal H-1 hingga H+${WartegConstants.MAX_HARI_KE} untuk melihat sisa kuota dapur (${WartegConstants.KAPASITAS_HARIAN} box/hari). Minimal pemesanan adalah ${WartegConstants.MINIMAL_BOX} box utama (paket nasi box atau nasi), sedangkan lauk & sayur porsi dapat ditambah bebas."
    ),
    GuideStep(
        number = "2",
        title = "Isi Form Checkout Tanpa Akun",
        description = "Masukkan nama lengkap (tanpa angka), nomor WhatsApp aktif, jam pengambilan (${WartegConstants.JAM_BUKA}–${WartegConstants.JAM_TUTUP} WIB), dan catatan bila ada. Pemesanan mulai ${WartegConstants.MIN_BOX_DISKON} box utama otomatis mendapat diskon ${WartegConstants.PERSEN_DISKON}%."
    ),
    GuideStep(
        number = "3",
        title = "Bayar via QRIS & Unggah Bukti",
        description = "Scan atau simpan gambar QRIS resmi ${WartegConstants.NAMA_WARTEG}, transfer sesuai total tagihan bersih, lalu unggah bukti pembayaran lewat Kamera atau Galeri."
    ),
    GuideStep(
        number = "4",
        title = "Pantau Status & Ambil Mandiri",
        description = "Gunakan tab Cek Status dengan nomor WhatsApp untuk memantau verifikasi dan progres dapur. Ambil pesanan langsung di ${WartegConstants.ALAMAT} dengan menunjukkan kode pesanan—nota fisik asli diserahkan di lokasi."
    )
)

@Composable
fun PanduanScreen(
    onNavigateRoute: (String) -> Unit,
    onAdminTrigger: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var versionTapCount by remember { mutableIntStateOf(0) }
    var lastTapMillis by remember { mutableLongStateOf(0L) }

    Scaffold(
        containerColor = WartegColors.CreamBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CustomerTopAppBar(
                subtitle = "Panduan Pemesanan & Lokasi Warteg",
                onAdminTrigger = onAdminTrigger
            )
        },
        bottomBar = {
            CustomerBottomBar(
                currentRoute = WartegRoutes.CUSTOMER_PANDUAN,
                onNavigateRoute = onNavigateRoute
            )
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
                WartegCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Ketentuan Layanan Katering",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = WartegColors.EspressoInk
                        )
                        LeaderLine(
                            label = "Minimal Order",
                            value = "${WartegConstants.MINIMAL_BOX} box utama"
                        )
                        LeaderLine(
                            label = "Kapasitas Dapur",
                            value = "${WartegConstants.KAPASITAS_HARIAN} box / hari"
                        )
                        LeaderLine(
                            label = "Jadwal Pre-Order",
                            value = "H-1 s.d. H+${WartegConstants.MAX_HARI_KE}"
                        )
                        LeaderLine(
                            label = "Jam Pengambilan",
                            value = "${WartegConstants.JAM_BUKA} – ${WartegConstants.JAM_TUTUP} WIB"
                        )
                        LeaderLine(
                            label = "Diskon Rombongan",
                            value = "${WartegConstants.PERSEN_DISKON}% (>= ${WartegConstants.MIN_BOX_DISKON} box)",
                            valueColor = WartegColors.OkGreen
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Alur Pemesanan 4 Langkah",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = WartegColors.EspressoInk
                )
            }

            items(PANDUAN_STEPS, key = { it.number }) { step ->
                WartegCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(
                                    color = WartegColors.TerracottaAccent,
                                    shape = RoundedCornerShape(WartegDimens.ControlRadius)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = step.number,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = step.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = WartegColors.EspressoInk
                            )
                            Text(
                                text = step.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = WartegColors.InkSoft
                            )
                        }
                    }
                }
            }

            item {
                WartegCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = WartegColors.TerracottaAccent
                            )
                            Text(
                                text = "Lokasi Pengambilan Mandiri",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = WartegColors.EspressoInk
                            )
                        }

                        Text(
                            text = WartegConstants.NAMA_WARTEG,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = WartegColors.EspressoInk
                        )
                        Text(
                            text = WartegConstants.ALAMAT,
                            style = MaterialTheme.typography.bodyMedium,
                            color = WartegColors.InkSoft
                        )
                        Text(
                            text = "WhatsApp / Telepon: ${WartegConstants.TELEPON_DISPLAY}",
                            style = MaterialTheme.typography.bodySmall,
                            color = WartegColors.InkSoft
                        )

                        DashedDivider()

                        WartegPrimaryButton(
                            text = "Buka Google Maps",
                            onClick = {
                                val query = Uri.encode("Jl. BDN 1 Cilandak Barat, Jakarta Selatan")
                                val mapsIntent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://maps.google.com/?q=$query")
                                )
                                runCatching {
                                    context.startActivity(mapsIntent)
                                }.onFailure {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Tidak dapat membuka Google Maps.")
                                    }
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Map,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        WartegSecondaryButton(
                            text = "Hubungi Warteg via WhatsApp",
                            onClick = {
                                val ok = WhatsAppHelper.openWhatsAppUrl(
                                    context = context,
                                    url = "https://wa.me/${WartegConstants.WHATSAPP_NUMBER}"
                                )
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
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                val interactionSource = remember { MutableInteractionSource() }
                Text(
                    text = "${WartegConstants.NAMA_WARTEG} • Versi ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall,
                    color = WartegColors.EdgeMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null
                        ) {
                            val now = System.currentTimeMillis()
                            val nextCount = if (now - lastTapMillis > 2_500L) 1 else versionTapCount + 1
                            lastTapMillis = now
                            if (nextCount >= 5) {
                                versionTapCount = 0
                                onAdminTrigger()
                            } else {
                                versionTapCount = nextCount
                            }
                        }
                        .padding(vertical = 12.dp)
                )
            }
        }
    }
}
