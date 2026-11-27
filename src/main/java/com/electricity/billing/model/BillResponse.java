package com.electricity.billing.model;

import java.util.List;

/**
 * Complete, server-computed bill. Amounts are in rupees; every value is derived
 * by {@link com.electricity.billing.service.BillingService} from the validated
 * request - the browser never supplies authoritative numbers.
 *
 * @param billNumber    generated receipt number, e.g. EBG-20261127-0042
 * @param consumerName  consumer's full name
 * @param consumerNumber consumer / account number
 * @param address       consumer address (may be empty)
 * @param billingMonth  billing month in {@code YYYY-MM} form
 * @param units         units (kWh) consumed
 * @param slabs         progressive slab breakdown (only non-empty slabs listed)
 * @param energyCharge  sum of all slab charges
 * @param fixedCharge   standing fixed charge (always included)
 * @param totalAmount   energy charge + fixed charge
 * @param totalInWords  total amount spelled out in words (Indian numbering)
 * @param generatedAt   ISO-8601 timestamp (with offset) of the calculation
 */
public record BillResponse(
        String billNumber,
        String consumerName,
        String consumerNumber,
        String address,
        String billingMonth,
        int units,
        List<SlabLine> slabs,
        double energyCharge,
        double fixedCharge,
        double totalAmount,
        String totalInWords,
        String generatedAt) {
}
