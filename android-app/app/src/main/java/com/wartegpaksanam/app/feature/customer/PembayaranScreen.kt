package com.wartegpaksanam.app.feature.customer

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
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
import com.wartegpaksanam.app.core.util.Formatters
import com.wartegpaksanam.app.core.util.MediaHelper
import com.wartegpaksanam.app.core.util.WartegConstants
import com.wartegpaksanam.app.core.util.WhatsAppHelper
import com.wartegpaksanam.app.data.model.OrderWithDetailsDto
import com.wartegpaksanam.app.data.model.StoreConfigDto
import com.wartegpaksanam.app.data.model.toWaOrderPayload
import kotlinx.coroutines.launch

@Composable
fun PembayaranScreen(
    viewModel: PembayaranViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToInvoice: (kode: String, token: String) -> Unit,
    onAdminTrigger: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingQrisSaveUrl by rememberSaveable { mutableStateOf<String?>(null) }

    fun handlePickedImageUri(uri: Uri) {
        scope.launch {
            val prepared = MediaHelper.prepareUploadImage(context, uri)
            prepared.onSuccess { file ->
                viewModel.uploadPaymentProof(file)
            }.onFailure { err ->
                viewModel.showFeedback(err.message ?: "Gagal memproses gambar yang dipilih.")
            }
        }
    }

    fun executeSaveQris(qrisUrl: String, kodeOrder: String) {
        scope.launch {
            viewModel.setSavingQris(true)
            val result = MediaHelper.saveImageUrlToGallery(
                context = context,
                imageUrl = qrisUrl,
                displayName = "QRIS_Warteg_${kodeOrder}"
            )
            viewModel.setSavingQris(false)
            result.onSuccess {
                viewModel.showFeedback("Gambar QRIS berhasil disimpan ke Galeri.")
            }.onFailure { err ->
                viewModel.showFeedback(err.message ?: "Gagal menyimpan QRIS ke Galeri.")
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uriStr = pendingCameraUriString
        pendingCameraUriString = null
        if (success && !uriStr.isNullOrBlank()) {
            handlePickedImageUri(Uri.parse(uriStr))
        }
    }

    val pickMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            handlePickedImageUri(uri)
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val url = pendingQrisSaveUrl
        val kodeOrder = state.order?.kode ?: state.kode
        pendingQrisSaveUrl = null
        if (granted && !url.isNullOrBlank()) {
            executeSaveQris(url, kodeOrder)
        } else if (!granted) {
            viewModel.showFeedback("Izin penyimpanan diperlukan untuk menyimpan QRIS ke Galeri.")
        }
    }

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
                subtitle = "Pembayaran QRIS • ${state.kode}",
                onNavigateBack = onNavigateBack,
                onAdminTrigger = onAdminTrigger,
                trailingAction = {
                    IconButton(
                        onClick = { viewModel.loadOrderDetail() },
                        modifier = Modifier.size(WartegDimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Segarkan status pembayaran",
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
                LoadingView(message = "Memuat detail pembayaran...")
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
                    title = "Gagal Memuat Pesanan",
                    message = state.errorMessage ?: "Detail pesanan tidak ditemukan."
                )
                WartegPrimaryButton(
                    text = "Muat Ulang",
                    onClick = { viewModel.loadOrderDetail() },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            return@Scaffold
        }

        val paymentMeta = Formatters.getPaymentStatusMeta(order.statusBayar)
        val kitchenMeta = Formatters.getKitchenStatusMeta(order.status)
        val isPaid = Formatters.isPaidStatus(order.statusBayar)
        val isExpiredOrCancelled = order.statusBayar == "kedaluwarsa" || order.statusBayar == "dibatalkan"
        val canUploadProof = !isPaid && !isExpiredOrCancelled

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!state.errorMessage.isNullOrBlank()) {
                item {
                    NoticeBanner(
                        tone = WartegTone.WARN,
                        message = state.errorMessage!!
                    )
                }
            }

            if (order.statusBayar == "ditolak") {
                item {
                    NoticeBanner(
                        tone = WartegTone.BAD,
                        title = "Bukti Pembayaran Ditolak",
                        message = order.alasanTolak?.takeIf { it.isNotBlank() }
                            ?: "Bukti transfer tidak sesuai. Silakan unggah ulang bukti pembayaran yang benar."
                    )
                }
            } else if (order.statusBayar == "menunggu_verifikasi") {
                item {
                    NoticeBanner(
                        tone = WartegTone.NEUTRAL,
                        title = "Bukti Sudah Diterima",
                        message = "Admin sedang memeriksa bukti pembayaran Anda. Anda dapat menyegarkan halaman ini atau konfirmasi melalui WhatsApp."
                    )
                }
            } else if (isPaid) {
                item {
                    NoticeBanner(
                        tone = WartegTone.OK,
                        title = "Pembayaran Terverifikasi Lunas",
                        message = "Pesanan Anda telah terverifikasi. Simpan invoice dan tunjukkan kode ${order.kode} saat pengambilan."
                    )
                }
            }

            item {
                OrderSummaryPaymentCard(
                    order = order,
                    paymentLabel = paymentMeta.label,
                    paymentTone = paymentMeta.tone,
                    kitchenLabel = kitchenMeta.label,
                    kitchenTone = kitchenMeta.tone,
                    onCopyKode = {
                        copyTextToClipboard(context, "Kode Pesanan", order.kode)
                        viewModel.showFeedback("Kode pesanan ${order.kode} disalin.")
                    },
                    onCopyNominal = {
                        copyTextToClipboard(context, "Nominal Bayar", order.nominalBayar.toString())
                        viewModel.showFeedback("Nominal ${Formatters.formatRupiah(order.nominalBayar)} disalin.")
                    }
                )
            }

            item {
                QrisCardSection(
                    config = state.config,
                    nominalBayar = order.nominalBayar,
                    isSaving = state.isSavingQris,
                    onSaveQris = { qrisUrl ->
                        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.WRITE_EXTERNAL_STORAGE
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                executeSaveQris(qrisUrl, order.kode)
                            } else {
                                pendingQrisSaveUrl = qrisUrl
                                storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            }
                        } else {
                            executeSaveQris(qrisUrl, order.kode)
                        }
                    }
                )
            }

            item {
                UploadProofCardSection(
                    order = order,
                    canUpload = canUploadProof,
                    isUploading = state.isUploading,
                    onCaptureCamera = {
                        runCatching {
                            val cameraUri = MediaHelper.createTempCameraUri(context)
                            pendingCameraUriString = cameraUri.toString()
                            takePictureLauncher.launch(cameraUri)
                        }.onFailure { err ->
                            pendingCameraUriString = null
                            viewModel.showFeedback(err.message ?: "Kamera tidak tersedia di perangkat ini.")
                        }
                    },
                    onPickGallery = {
                        runCatching {
                            pickMediaLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }.onFailure { err ->
                            viewModel.showFeedback(err.message ?: "Galeri tidak dapat dibuka.")
                        }
                    }
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    WartegPrimaryButton(
                        text = "Konfirmasi ke WhatsApp Warteg",
                        onClick = {
                            val url = WhatsAppHelper.buildCustomerConfirmWaUrl(order.toWaOrderPayload())
                            val opened = WhatsAppHelper.openWhatsAppUrl(context, url)
                            if (!opened) {
                                viewModel.showFeedback("Tidak dapat membuka WhatsApp atau browser di perangkat ini.")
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

                    WartegSecondaryButton(
                        text = "Lihat Nota / Invoice",
                        onClick = { onNavigateToInvoice(order.kode, state.token) },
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
            }
        }
    }
}

@Composable
private fun OrderSummaryPaymentCard(
    order: OrderWithDetailsDto,
    paymentLabel: String,
    paymentTone: WartegTone,
    kitchenLabel: String,
    kitchenTone: WartegTone,
    onCopyKode: () -> Unit,
    onCopyNominal: () -> Unit
) {
    WartegCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadge(label = paymentLabel, tone = paymentTone)
                StatusBadge(label = kitchenLabel, tone = kitchenTone)
            }

            Surface(
                shape = RoundedCornerShape(WartegDimens.ControlRadius),
                color = WartegColors.CreamBackground,
                border = BorderStroke(1.dp, WartegColors.RuleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Kode Pesanan",
                            style = MaterialTheme.typography.labelSmall,
                            color = WartegColors.InkSoft
                        )
                        Text(
                            text = order.kode,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = WartegColors.EspressoInk
                        )
                    }
                    WartegSecondaryButton(
                        text = "Salin Kode",
                        onClick = onCopyKode,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(WartegDimens.ControlRadius),
                color = WartegColors.SandSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Total yang Harus Dibayar",
                            style = MaterialTheme.typography.labelSmall,
                            color = WartegColors.InkSoft
                        )
                        Text(
                            text = Formatters.formatRupiah(order.nominalBayar),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = WartegColors.TerracottaAccent
                        )
                    }
                    WartegSecondaryButton(
                        text = "Salin Nominal",
                        onClick = onCopyNominal,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }

            DashedDivider()
            LeaderLine(label = "Pemesan", value = order.namaPelanggan)
            LeaderLine(
                label = "Jadwal Ambil",
                value = "${Formatters.formatTanggalSingkat(order.tanggalAmbil)}, ${Formatters.formatJamWib(order.jamAmbil)}"
            )
            if (!order.bayarKedaluwarsaPada.isNullOrBlank() && !Formatters.isPaidStatus(order.statusBayar)) {
                LeaderLine(
                    label = "Batas Pembayaran",
                    value = Formatters.formatDateTimeWib(order.bayarKedaluwarsaPada),
                    valueColor = WartegColors.WarnAmber
                )
            }
        }
    }
}

@Composable
private fun QrisCardSection(
    config: StoreConfigDto?,
    nominalBayar: Int,
    isSaving: Boolean,
    onSaveQris: (String) -> Unit
) {
    val qrisUrl = config?.qrisGambarUrl.orEmpty()
    WartegCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Scan QRIS Resmi ${WartegConstants.NAMA_WARTEG}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = WartegColors.EspressoInk,
                textAlign = TextAlign.Center
            )

            if (!config?.qrisNamaMerchant.isNullOrBlank()) {
                Text(
                    text = buildString {
                        append(config!!.qrisNamaMerchant)
                        if (config.qrisNmid.isNotBlank()) {
                            append(" • NMID: ${config.qrisNmid}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = WartegColors.InkSoft,
                    textAlign = TextAlign.Center
                )
            }

            if (qrisUrl.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(WartegDimens.CardRadius))
                        .background(WartegColors.CreamBackground),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = qrisUrl,
                        contentDescription = "QRIS Pembayaran Warteg Pak Sanam",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                    )
                }

                WartegSecondaryButton(
                    text = "Simpan QRIS ke Galeri",
                    onClick = { onSaveQris(qrisUrl) },
                    loading = isSaving,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(WartegDimens.ControlRadius))
                        .background(WartegColors.SandSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.QrCode2,
                            contentDescription = null,
                            tint = WartegColors.InkSoft,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Gambar QRIS belum tersedia dari server.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WartegColors.InkSoft,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            val instruksi = config?.qrisInstruksi?.takeIf { it.isNotBlank() }
                ?: "Scan QRIS di atas melalui e-wallet atau mobile banking, masukkan nominal ${Formatters.formatRupiah(nominalBayar)}, lalu unggah tangkapan layar bukti transfer."
            Text(
                text = instruksi,
                style = MaterialTheme.typography.bodySmall,
                color = WartegColors.InkSoft,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun UploadProofCardSection(
    order: OrderWithDetailsDto,
    canUpload: Boolean,
    isUploading: Boolean,
    onCaptureCamera: () -> Unit,
    onPickGallery: () -> Unit
) {
    WartegCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Bukti Pembayaran",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = WartegColors.EspressoInk
            )

            if (!order.buktiBayarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = order.buktiBayarUrl,
                    contentDescription = "Bukti pembayaran terunggah",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(WartegDimens.ControlRadius))
                        .background(WartegColors.CreamBackground)
                )
                if (!order.buktiBayarPada.isNullOrBlank()) {
                    Text(
                        text = "Diunggah pada ${Formatters.formatDateTimeWib(order.buktiBayarPada)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = WartegColors.InkSoft
                    )
                }
            } else {
                Text(
                    text = "Belum ada bukti transfer yang diunggah. Format JPG/PNG/WebP maksimal 5 MB (dikompresi otomatis).",
                    style = MaterialTheme.typography.bodySmall,
                    color = WartegColors.InkSoft
                )
            }

            if (canUpload) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WartegPrimaryButton(
                        text = "Kamera",
                        onClick = onCaptureCamera,
                        loading = isUploading,
                        enabled = !isUploading,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    WartegSecondaryButton(
                        text = "Galeri",
                        onClick = onPickGallery,
                        enabled = !isUploading,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.PhotoLibrary,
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

private fun copyTextToClipboard(context: Context, label: String, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    manager.setPrimaryClip(ClipData.newPlainText(label, text))
}
