package com.electricity.billing.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Incoming bill request (JSON body of {@code POST /api/bills/calculate} and
 * {@code POST /api/bills/pdf}).
 *
 * <p>All fields are validated on the backend; the browser-side checks are only
 * a convenience. Units must be a whole number between 0 and 100000 - non-integer
 * values are rejected by Jackson ({@code accept-float-as-int=false}) before bean
 * validation even runs.</p>
 *
 * @param consumerName   consumer's full name (2-80 chars)
 * @param consumerNumber consumer / account number (3-20 letters, digits, / or -)
 * @param address        optional correspondence address
 * @param billingMonth   optional billing month in {@code YYYY-MM} form
 *                       (defaults to the current month)
 * @param units          units (kWh) consumed - required, 0 &le; units &le; 100000
 * @param billNumber     optional existing receipt number (used when re-printing a
 *                       stored bill so the PDF matches the on-screen receipt);
 *                       ignored unless it matches {@code EBG-yyyymmdd-nnnn}
 * @param generatedAt    optional original generation timestamp (ISO-8601),
 *                       reused for re-prints when parseable
 */
public record BillRequest(

        @NotBlank(message = "Consumer name is required")
        @Size(min = 2, max = 80, message = "Consumer name must be between 2 and 80 characters")
        String consumerName,

        @NotBlank(message = "Consumer number is required")
        @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9/-]{2,19}$",
                message = "Consumer number must be 3-20 characters (letters, digits, / or -)")
        String consumerNumber,

        @Size(max = 160, message = "Address must be at most 160 characters")
        String address,

        @Pattern(regexp = "^\\d{4}-(0[1-9]|1[0-2])$",
                message = "Billing month must use the YYYY-MM format")
        String billingMonth,

        @NotNull(message = "Units consumed is required")
        @Min(value = 0, message = "Units cannot be negative")
        @Max(value = 100000, message = "Units cannot exceed 100000")
        Integer units,

        String billNumber,

        String generatedAt) {
}
