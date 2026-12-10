package com.wartegpaksanam.app.core.print

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.wartegpaksanam.app.core.util.Formatters
import com.wartegpaksanam.app.core.util.WartegConstants

data class CateringPrintItem(
    val namaMenu: String,
    val unit: String,
    val jumlah: Int,
    val hargaSatuan: Int,
    val subtotal: Int
)

data class CateringPrintData(
    val kode: String,
    val namaPelanggan: String,
    val noWa: String,
    val tanggalAmbil: String,
    val jamAmbil: String,
    val status: String,
    val statusBayar: String,
    val totalBox: Int,
    val totalHarga: Int,
    val diskon: Int,
    val nominalBayar: Int,
    val catatan: String? = null,
    val dibuatPada: String? = null,
    val dibayarPada: String? = null,
    val items: List<CateringPrintItem> = emptyList()
)

data class PosPrintItem(
    val namaMenu: String,
    val unit: String,
    val jumlah: Int,
    val hargaSatuan: Int,
    val subtotal: Int
)

data class PosPrintData(
    val kodeStruk: String,
    val tipePesanan: String,
    val metodeBayar: String,
    val totalItem: Int,
    val totalHarga: Int,
    val uangDiterima: Int,
    val kembalian: Int,
    val dibuatPada: String,
    val catatan: String? = null,
    val items: List<PosPrintItem> = emptyList()
)

/**
 * Generator HTML invoice katering & struk kasir Fast POS + adaptor cetak PDF Android `PrintManager`.
 * Seluruh field input/merchant di-escape dengan [escapeHtml] sebelum disusun menjadi HTML.
 */
object ReceiptPdfPrinter {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val activePrintWebViews = mutableSetOf<WebView>()

    fun escapeHtml(raw: String?): String {
        if (raw.isNullOrEmpty()) return ""
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&#39;")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun buildCateringInvoiceHtml(order: CateringPrintData): String {
        val paymentMeta = Formatters.getPaymentStatusMeta(order.statusBayar)
        val isPaid = Formatters.isPaidStatus(order.statusBayar)
        val badgeClass = if (isPaid) "badge-ok" else "badge-warn"

        val itemsHtml = if (order.items.isEmpty()) {
            """<p class="muted">Rincian menu tidak tersedia.</p>"""
        } else {
            order.items.joinToString("\n") { item ->
                """
                <div class="item-row">
                  <div class="item-main">
                    <span class="item-name">${escapeHtml(item.namaMenu)}</span>
                    <span class="item-subtotal">${escapeHtml(Formatters.formatRupiah(item.subtotal))}</span>
                  </div>
                  <div class="item-sub">${item.jumlah} ${escapeHtml(item.unit)} x ${escapeHtml(Formatters.formatRupiah(item.hargaSatuan))}</div>
                </div>
                """.trimIndent()
            }
        }

        val diskonText = if (order.diskon > 0) {
            "-${Formatters.formatRupiah(order.diskon)}"
        } else {
            "Rp 0"
        }

        val catatanHtml = order.catatan?.takeIf { it.isNotBlank() }?.let { note ->
            """
            <div class="note-box">
              <strong>Catatan Pemesan:</strong> ${escapeHtml(note)}
            </div>
            """.trimIndent()
        }.orEmpty()

        val dibuatText = order.dibuatPada?.takeIf { it.isNotBlank() }?.let { ts ->
            "Dibuat: ${Formatters.formatDateTimeWib(ts)}"
        }.orEmpty()
        val dibayarText = order.dibayarPada?.takeIf { it.isNotBlank() }?.let { ts ->
            val prefix = if (dibuatText.isNotEmpty()) " | " else ""
            "${prefix}Diverifikasi lunas: ${Formatters.formatDateTimeWib(ts)}"
        }.orEmpty()

        return """
        <!DOCTYPE html>
        <html lang="id">
        <head>
          <meta charset="UTF-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <title>Invoice ${escapeHtml(order.kode)}</title>
          <style>
            * { box-sizing: border-box; }
            body {
              margin: 0;
              padding: 20px;
              font-family: sans-serif;
              color: #231815;
              background: #ffffff;
              font-size: 13px;
              line-height: 1.5;
            }
            .sheet {
              max-width: 720px;
              margin: 0 auto;
              border: 1px solid #e3d6c8;
              border-radius: 10px;
              padding: 24px;
            }
            .header {
              display: flex;
              justify-content: space-between;
              align-items: flex-start;
              gap: 16px;
              border-bottom: 2px solid #231815;
              padding-bottom: 14px;
            }
            .brand { font-size: 20px; font-weight: 800; margin: 0 0 4px 0; }
            .muted { color: #5c4a41; margin: 2px 0; }
            .code-col { text-align: right; }
            .code-label { font-size: 11px; font-weight: 700; color: #5c4a41; text-transform: uppercase; }
            .code-val { font-size: 18px; font-weight: 800; margin: 2px 0 6px 0; }
            .badge {
              display: inline-block;
              padding: 3px 8px;
              border-radius: 4px;
              font-size: 11px;
              font-weight: 700;
            }
            .badge-ok { background: #e6f4ea; color: #14633d; }
            .badge-warn { background: #fdf0d5; color: #7a3b00; }
            .grid {
              display: flex;
              justify-content: space-between;
              gap: 16px;
              margin-top: 16px;
            }
            .grid-right { text-align: right; }
            .section-title { font-size: 11px; font-weight: 700; color: #5c4a41; margin-bottom: 2px; }
            .strong { font-weight: 700; }
            hr.dashed { border: 0; border-top: 1px dashed #c9b8a6; margin: 16px 0; }
            h2 { font-size: 13px; font-weight: 800; margin: 0 0 10px 0; }
            .item-row { margin-bottom: 10px; }
            .item-main { display: flex; justify-content: space-between; gap: 12px; font-weight: 700; }
            .item-sub { font-size: 12px; color: #5c4a41; }
            .totals { margin-left: auto; max-width: 320px; }
            .total-line { display: flex; justify-content: space-between; margin-bottom: 6px; color: #5c4a41; }
            .total-line strong { color: #231815; }
            .discount-line { color: #14633d; }
            .discount-line strong { color: #14633d; }
            .grand-total {
              display: flex;
              justify-content: space-between;
              border-top: 2px solid #231815;
              padding-top: 8px;
              margin-top: 8px;
              font-size: 15px;
              font-weight: 800;
            }
            .note-box {
              margin-top: 12px;
              padding: 10px 12px;
              border: 1px solid #e3d6c8;
              border-radius: 6px;
              background: #faf7f2;
              font-size: 12px;
            }
            .footer-box {
              margin-top: 16px;
              padding: 12px;
              border: 1px solid #e3d6c8;
              border-radius: 6px;
              background: #faf7f2;
              font-size: 12px;
              color: #5c4a41;
            }
            .footer-title { font-weight: 700; color: #231815; margin: 0 0 4px 0; }
            .timestamps { margin-top: 8px; font-size: 11px; }
          </style>
        </head>
        <body>
          <div class="sheet">
            <div class="header">
              <div>
                <h1 class="brand">${escapeHtml(WartegConstants.NAMA_WARTEG)}</h1>
                <p class="muted">${escapeHtml(WartegConstants.ALAMAT)}</p>
                <p class="muted">WhatsApp: ${escapeHtml(WartegConstants.TELEPON_DISPLAY)}</p>
              </div>
              <div class="code-col">
                <div class="code-label">Invoice Pesanan Katering</div>
                <div class="code-val">${escapeHtml(order.kode)}</div>
                <span class="badge $badgeClass">${escapeHtml(paymentMeta.label)}</span>
              </div>
            </div>

            <div class="grid">
              <div>
                <div class="section-title">Pemesan</div>
                <div class="strong">${escapeHtml(order.namaPelanggan)}</div>
                <div class="muted">WhatsApp: ${escapeHtml(order.noWa)}</div>
              </div>
              <div class="grid-right">
                <div class="section-title">Jadwal Ambil Mandiri</div>
                <div class="strong">${escapeHtml(Formatters.formatTanggalIndo(order.tanggalAmbil))}</div>
                <div class="muted">Pukul ${escapeHtml(Formatters.formatJamWib(order.jamAmbil))} (Status dapur: ${escapeHtml(order.status)})</div>
              </div>
            </div>

            <hr class="dashed" />

            <h2>Rincian Item</h2>
            $itemsHtml

            <hr class="dashed" />

            <div class="totals">
              <div class="total-line">
                <span>Total jumlah</span>
                <strong>${order.totalBox} box</strong>
              </div>
              <div class="total-line">
                <span>Subtotal</span>
                <strong>${escapeHtml(Formatters.formatRupiah(order.totalHarga))}</strong>
              </div>
              <div class="total-line discount-line">
                <span>Diskon 5% (mulai 80 box)</span>
                <strong>${escapeHtml(diskonText)}</strong>
              </div>
              <div class="grand-total">
                <span>Total Bayar</span>
                <span>${escapeHtml(Formatters.formatRupiah(order.nominalBayar))}</span>
              </div>
            </div>

            $catatanHtml

            <div class="footer-box">
              <p class="footer-title">Keterangan Pengambilan dan Nota Fisik</p>
              <p style="margin:0;">
                Invoice digital ini bersifat opsional. Pesanan diambil langsung di
                <strong>${escapeHtml(WartegConstants.LOKASI_AMBIL)}</strong> dengan menunjukkan kode
                <strong>${escapeHtml(order.kode)}</strong>. Nota fisik asli diserahkan langsung saat pengambilan pesanan.
              </p>
              ${if (dibuatText.isNotEmpty() || dibayarText.isNotEmpty()) """<p class="timestamps">${escapeHtml(dibuatText + dibayarText)}</p>""" else ""}
            </div>
          </div>
        </body>
        </html>
        """.trimIndent()
    }

    fun buildPosReceiptHtml(tx: PosPrintData): String {
        val tipeLabel = if (tx.tipePesanan.equals("dine_in", ignoreCase = true)) {
            "Makan di Tempat"
        } else {
            "Bungkus"
        }
        val isQris = tx.metodeBayar.equals("qris", ignoreCase = true)
        val metodeLabel = if (isQris) "QRIS" else "Tunai"

        val itemsHtml = if (tx.items.isEmpty()) {
            """<p class="muted">Tidak ada item.</p>"""
        } else {
            tx.items.joinToString("\n") { item ->
                """
                <div class="item">
                  <div class="row">
                    <span class="name">${escapeHtml(item.namaMenu)}</span>
                    <span class="amt">${escapeHtml(Formatters.formatRupiah(item.subtotal))}</span>
                  </div>
                  <div class="sub">${item.jumlah} ${escapeHtml(item.unit)} x ${escapeHtml(Formatters.formatRupiah(item.hargaSatuan))}</div>
                </div>
                """.trimIndent()
            }
        }

        val catatanHtml = tx.catatan?.takeIf { it.isNotBlank() }?.let { note ->
            """
            <hr class="dashed" />
            <div class="note"><strong>Catatan:</strong> ${escapeHtml(note)}</div>
            """.trimIndent()
        }.orEmpty()

        return """
        <!DOCTYPE html>
        <html lang="id">
        <head>
          <meta charset="UTF-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <title>Struk ${escapeHtml(tx.kodeStruk)}</title>
          <style>
            * { box-sizing: border-box; }
            body {
              margin: 0;
              padding: 16px;
              font-family: sans-serif;
              color: #231815;
              background: #ffffff;
              font-size: 12px;
              line-height: 1.45;
            }
            .receipt {
              max-width: 360px;
              margin: 0 auto;
              border: 1px solid #e3d6c8;
              border-radius: 8px;
              padding: 18px;
            }
            .center { text-align: center; }
            .brand { font-size: 16px; font-weight: 800; margin: 0 0 2px 0; }
            .muted { color: #5c4a41; margin: 1px 0; font-size: 11px; }
            hr.dashed { border: 0; border-top: 1px dashed #c9b8a6; margin: 12px 0; }
            .row { display: flex; justify-content: space-between; gap: 8px; }
            .meta { margin-bottom: 4px; }
            .item { margin-bottom: 8px; }
            .name { font-weight: 700; }
            .amt { font-weight: 700; white-space: nowrap; }
            .sub { color: #5c4a41; font-size: 11px; }
            .grand { font-size: 14px; font-weight: 800; margin: 4px 0; }
            .note { font-size: 11px; color: #5c4a41; }
            .footer { margin-top: 12px; text-align: center; font-size: 11px; color: #5c4a41; }
          </style>
        </head>
        <body>
          <div class="receipt">
            <div class="center">
              <h1 class="brand">${escapeHtml(WartegConstants.NAMA_WARTEG)}</h1>
              <p class="muted">${escapeHtml(WartegConstants.ALAMAT)}</p>
              <p class="muted">Telp/WA: ${escapeHtml(WartegConstants.TELEPON_DISPLAY)}</p>
            </div>

            <hr class="dashed" />

            <div class="row meta"><span>No. Struk</span><strong>${escapeHtml(tx.kodeStruk)}</strong></div>
            <div class="row meta"><span>Waktu</span><span>${escapeHtml(Formatters.formatDateTimeWib(tx.dibuatPada))}</span></div>
            <div class="row meta"><span>Tipe</span><span>${escapeHtml(tipeLabel)}</span></div>
            <div class="row meta"><span>Metode</span><span>${escapeHtml(metodeLabel)}</span></div>

            <hr class="dashed" />

            $itemsHtml

            <hr class="dashed" />

            <div class="row meta"><span>Total Item</span><strong>${tx.totalItem}</strong></div>
            <div class="row grand"><span>Total Bayar</span><span>${escapeHtml(Formatters.formatRupiah(tx.totalHarga))}</span></div>
            <div class="row meta"><span>Uang Diterima</span><span>${escapeHtml(Formatters.formatRupiah(tx.uangDiterima))}</span></div>
            <div class="row meta"><span>Kembalian</span><strong>${escapeHtml(Formatters.formatRupiah(tx.kembalian))}</strong></div>

            $catatanHtml

            <hr class="dashed" />
            <div class="footer">Terima kasih telah menikmati hidangan ${escapeHtml(WartegConstants.NAMA_WARTEG)}.</div>
          </div>
        </body>
        </html>
        """.trimIndent()
    }

    private tailrec fun findActivity(context: Context): Activity? = when (context) {
        is Activity -> context
        is ContextWrapper -> findActivity(context.baseContext)
        else -> null
    }

    /**
     * Merender HTML secara offscreen dengan `WebView` pada Main thread dan memicu dialog cetak / simpan PDF Android `PrintManager`.
     */
    fun printHtmlDocument(context: Context, jobName: String, htmlContent: String) {
        val activity = findActivity(context) ?: return
        if (activity.isFinishing || activity.isDestroyed) return

        val runOnMain = Runnable {
            if (activity.isFinishing || activity.isDestroyed) return@Runnable
            val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return@Runnable
            val webView = WebView(activity).apply {
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
            }
            activePrintWebViews.add(webView)

            fun cleanupWebView(view: WebView) {
                mainHandler.post {
                    if (activePrintWebViews.remove(view)) {
                        view.destroy()
                    }
                }
            }

            webView.webViewClient = object : WebViewClient() {
                private var printStarted = false

                override fun onPageFinished(view: WebView?, url: String?) {
                    if (printStarted || view == null) return
                    if (activity.isFinishing || activity.isDestroyed) {
                        cleanupWebView(view)
                        return
                    }
                    printStarted = true

                    val delegateAdapter = view.createPrintDocumentAdapter(jobName)
                    val safeAdapter = CleanupPrintDocumentAdapter(delegateAdapter) {
                        cleanupWebView(view)
                    }
                    try {
                        printManager.print(jobName, safeAdapter, null)
                    } catch (_: Throwable) {
                        cleanupWebView(view)
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true && view != null && !printStarted) {
                        cleanupWebView(view)
                    }
                }

                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?
                ): Boolean {
                    if (view != null) {
                        cleanupWebView(view)
                    }
                    return true
                }
            }

            webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
        }

        if (Looper.myLooper() == Looper.getMainLooper()) {
            runOnMain.run()
        } else {
            mainHandler.post(runOnMain)
        }
    }

    private class CleanupPrintDocumentAdapter(
        private val delegate: PrintDocumentAdapter,
        private val onFinished: () -> Unit
    ) : PrintDocumentAdapter() {

        override fun onStart() {
            delegate.onStart()
        }

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes?,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback?,
            extras: Bundle?
        ) {
            delegate.onLayout(oldAttributes, newAttributes, cancellationSignal, callback, extras)
        }

        override fun onWrite(
            pages: Array<out PageRange>?,
            destination: ParcelFileDescriptor?,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback?
        ) {
            delegate.onWrite(pages, destination, cancellationSignal, callback)
        }

        override fun onFinish() {
            try {
                delegate.onFinish()
            } finally {
                onFinished()
            }
        }
    }
}
