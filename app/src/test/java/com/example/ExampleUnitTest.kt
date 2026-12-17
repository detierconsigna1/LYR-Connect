package com.example

import com.example.model.ApplicationStatus
import com.example.model.ProductCategory
import com.example.model.UserRole
import com.example.model.calculateFinancingTerms
import com.example.model.formatPhp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun financingCalculation_computesDownPaymentAndMonthlyCorrectly() {
        val (downPayment, monthly) = calculateFinancingTerms(
            pricePhp = 50000.0,
            downPaymentPercent = 20L,
            termMonths = 12
        )
        assertEquals(10000.0, downPayment, 0.01)
        // Principal = 40000, add-on = 1.5% * 12 = 18% -> 47200 / 12 = 3933.33
        assertEquals(3933.33, monthly, 0.05)
    }

    @Test
    fun phpCurrencyFormatting_includesPesoSign() {
        val formatted = formatPhp(48990.0)
        assertTrue(formatted.startsWith("₱"))
        assertTrue(formatted.contains("48,990.00"))
    }

    @Test
    fun safeEnumDeserialization_handlesUnknownValuesGracefully() {
        assertEquals(UserRole.CUSTOMER, UserRole.fromRaw("UNKNOWN_ROLE"))
        assertEquals(UserRole.ADMIN, UserRole.fromRaw("admin"))
        assertEquals(ApplicationStatus.SUBMITTED, ApplicationStatus.fromRaw("NonExistent"))
        assertEquals(ApplicationStatus.APPROVED, ApplicationStatus.fromRaw("Approved"))
        assertTrue(ApplicationStatus.COMPLETED.isTerminal)
        assertFalse(ApplicationStatus.UNDER_REVIEW.isTerminal)
        assertEquals(ProductCategory.OTHER_PRODUCTS, ProductCategory.fromRaw("Unmapped"))
    }
}
