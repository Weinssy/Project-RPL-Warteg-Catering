package com.wartegpaksanam.app.feature.admin

import com.wartegpaksanam.app.data.model.OrderWithDetailsDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminRulesTest {

    private fun sampleOrder(
        status: String = "Menunggu Konfirmasi",
        statusBayar: String = "menunggu_verifikasi",
        buktiBayar: String? = null,
        buktiBayarUrl: String? = null
    ): OrderWithDetailsDto = OrderWithDetailsDto(
        id = 101L,
        kode = "WP-20261210-001",
        namaPelanggan = "Budi Santoso",
        noWa = "081234567890",
        tanggalAmbil = "2026-12-11",
        jamAmbil = "11:00",
        totalBox = 20,
        totalHarga = 500_000,
        diskon = 0,
        nominalBayar = 500_000,
        status = status,
        statusBayar = statusBayar,
        buktiBayar = buktiBayar,
        buktiBayarUrl = buktiBayarUrl,
        dibuatPada = "2026-12-10T08:00:00Z"
    )

    @Test
    fun `canApprovePayment returns false when buktiBayarUrl is null or blank`() {
        assertFalse(canApprovePayment(sampleOrder(buktiBayarUrl = null)))
        assertFalse(canApprovePayment(sampleOrder(buktiBayarUrl = "")))
        assertFalse(canApprovePayment(sampleOrder(buktiBayarUrl = "   ")))
    }

    @Test
    fun `canApprovePayment returns true only when buktiBayarUrl is non-null and non-blank`() {
        assertTrue(
            canApprovePayment(
                sampleOrder(buktiBayarUrl = "https://project-rpl-warteg-catering.vercel.app/uploads/bukti-101.jpg")
            )
        )
    }

    @Test
    fun `validNextKitchenStatuses rejects Sedang Dimasak when unpaid and never emits Dikonfirmasi`() {
        val unpaidTransitions = validNextKitchenStatuses(
            currentStatus = "Menunggu Konfirmasi",
            isPaid = false
        )
        assertFalse(unpaidTransitions.contains("Sedang Dimasak"))
        assertFalse(unpaidTransitions.contains("Dikonfirmasi"))
        assertTrue(unpaidTransitions.contains("Dibatalkan"))
    }

    @Test
    fun `validNextKitchenStatuses exposes valid RPC transitions when paid`() {
        val fromPending = validNextKitchenStatuses("Menunggu Konfirmasi", isPaid = true)
        assertEquals(
            listOf("Sedang Dimasak", "Siap Diambil", "Selesai", "Dibatalkan"),
            fromPending
        )
        assertFalse(fromPending.contains("Dikonfirmasi"))

        val fromCooking = validNextKitchenStatuses("Sedang Dimasak", isPaid = true)
        assertEquals(
            listOf("Siap Diambil", "Selesai", "Dibatalkan"),
            fromCooking
        )

        val fromReady = validNextKitchenStatuses("Siap Diambil", isPaid = true)
        assertEquals(
            listOf("Selesai", "Dibatalkan"),
            fromReady
        )
    }

    @Test
    fun `validNextKitchenStatuses returns empty for terminal states and never emits Dikonfirmasi even on legacy input`() {
        assertEquals(emptyList<String>(), validNextKitchenStatuses("Selesai", isPaid = true))
        assertEquals(emptyList<String>(), validNextKitchenStatuses("Dibatalkan", isPaid = true))
        assertEquals(emptyList<String>(), validNextKitchenStatuses("Selesai", isPaid = false))

        val legacyInput = validNextKitchenStatuses("Dikonfirmasi", isPaid = true)
        assertFalse(legacyInput.contains("Dikonfirmasi"))
        assertTrue(legacyInput.contains("Sedang Dimasak"))
    }
}
