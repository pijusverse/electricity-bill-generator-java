package com.electricity.billing.service;

import com.electricity.billing.model.BillRequest;
import com.electricity.billing.model.BillResponse;
import com.electricity.billing.model.SlabLine;
import com.electricity.billing.model.TariffSlab;
import com.electricity.billing.util.NumberToWords;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Authoritative billing service - the single place where electricity bills are
 * calculated. This is a direct port of the original console project's
 * {@code calculateEnergyCharge(int units)} method; the tariff rules are
 * preserved exactly and must stay illustrative (see the mini project report).
 *
 * <p>Progressive slab calculation:</p>
 * <pre>
 *   first  100 units : Rs 3.00 per unit
 *   next   100 units : Rs 5.00 per unit
 *   above  200 units : Rs 7.00 per unit
 *   fixed charge     : Rs 50.00 (always)
 * </pre>
 */
@Service
public class BillingService {

    // ------------------------------------------------------------------
    // Illustrative tariff constants - preserved from the console project.
    // Rates and the fixed charge live here only; never duplicate them.
    // ------------------------------------------------------------------
    public static final int SLAB_1_LIMIT = 100;
    public static final int SLAB_2_LIMIT = 200;
    public static final double SLAB_1_RATE = 3.00;
    public static final double SLAB_2_RATE = 5.00;
    public static final double SLAB_3_RATE = 7.00;
    public static final double FIXED_CHARGE = 50.00;

    /** Sanity cap for the web form; the console app had no such limit. */
    public static final int MAX_UNITS = 100_000;

    private static final DateTimeFormatter BILL_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final DateTimeFormatter ISO_FMT = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
    private static final java.util.regex.Pattern BILL_NUMBER_PATTERN =
            java.util.regex.Pattern.compile("^EBG-\\d{8}-\\d{4}$");

    /**
     * Produces the complete bill: slab breakdown, energy charge, fixed charge
     * and total. Bean validation runs in the web layer, but the service still
     * guards its own inputs (defense in depth) because it is the authoritative
     * calculator - any caller bypassing the controller cannot produce a bogus
     * bill.
     */
    public BillResponse generateBill(BillRequest request) {
        int units = request.units();
        if (units < 0 || units > MAX_UNITS) {
            throw new IllegalArgumentException(
                    "Units must be a whole number between 0 and " + MAX_UNITS);
        }

        List<SlabLine> slabs = computeSlabs(units);
        double energyCharge = slabs.stream().mapToDouble(SlabLine::amount).sum();
        double total = energyCharge + FIXED_CHARGE;

        String month = (request.billingMonth() == null || request.billingMonth().isBlank())
                ? LocalDateTime.now(ZoneOffset.UTC).format(MONTH_FMT)
                : request.billingMonth();

        return new BillResponse(
                resolveBillNumber(request.billNumber()),
                request.consumerName().trim(),
                request.consumerNumber().trim(),
                request.address() == null ? "" : request.address().trim(),
                month,
                units,
                slabs,
                energyCharge,
                FIXED_CHARGE,
                total,
                NumberToWords.rupees(Math.round(total)),
                resolveGeneratedAt(request.generatedAt()));
    }

    /** Accepts a well-formed client receipt number, otherwise mints a fresh one. */
    private String resolveBillNumber(String clientNumber) {
        if (clientNumber != null && BILL_NUMBER_PATTERN.matcher(clientNumber.trim()).matches()) {
            return clientNumber.trim();
        }
        return newBillNumber();
    }

    /** Accepts a parseable client timestamp (re-prints), otherwise stamps now. */
    private String resolveGeneratedAt(String clientTimestamp) {
        if (clientTimestamp != null && !clientTimestamp.isBlank()) {
            try {
                return OffsetDateTime.parse(clientTimestamp.trim()).format(ISO_FMT);
            } catch (Exception ignored) {
                // fall through to a fresh timestamp
            }
        }
        return LocalDateTime.now().atOffset(ZoneOffset.UTC).format(ISO_FMT);
    }

    /**
     * The progressive slab calculation, ported 1:1 from the original
     * {@code calculateEnergyCharge(int)} console method.
     *
     * <pre>
     * if units &le; 100        energy = units * 3
     * else if units &le; 200   energy = 100 * 3 + (units - 100) * 5
     * else                   energy = 100 * 3 + 100 * 5 + (units - 200) * 7
     * </pre>
     *
     * @return one {@link SlabLine} per non-empty slab, in billing order
     */
    List<SlabLine> computeSlabs(int units) {
        List<SlabLine> slabs = new ArrayList<>(3);

        int firstSlabUnits = Math.min(units, SLAB_1_LIMIT);
        int secondSlabUnits = Math.min(Math.max(units - SLAB_1_LIMIT, 0), SLAB_2_LIMIT - SLAB_1_LIMIT);
        int thirdSlabUnits = Math.max(units - SLAB_2_LIMIT, 0);

        if (firstSlabUnits > 0) {
            slabs.add(new SlabLine(
                    "First " + SLAB_1_LIMIT + " units", firstSlabUnits, SLAB_1_RATE,
                    firstSlabUnits * SLAB_1_RATE));
        }
        if (secondSlabUnits > 0) {
            slabs.add(new SlabLine(
                    "Next " + (SLAB_2_LIMIT - SLAB_1_LIMIT) + " units (above " + SLAB_1_LIMIT + ")",
                    secondSlabUnits, SLAB_2_RATE, secondSlabUnits * SLAB_2_RATE));
        }
        if (thirdSlabUnits > 0) {
            slabs.add(new SlabLine(
                    "Above " + SLAB_2_LIMIT + " units", thirdSlabUnits, SLAB_3_RATE,
                    thirdSlabUnits * SLAB_3_RATE));
        }
        return slabs;
    }

    /** Tariff rows for the dashboard's "Tariff at a glance" card. */
    public static List<TariffSlab> tariffSlabs() {
        return List.of(
                new TariffSlab("First 100 units", SLAB_1_RATE),
                new TariffSlab("Next 100 units (101 - 200)", SLAB_2_RATE),
                new TariffSlab("Above 200 units", SLAB_3_RATE));
    }

    /** Generates a receipt number like {@code EBG-20261127-0042}. */
    private String newBillNumber() {
        String date = LocalDateTime.now(ZoneOffset.UTC).format(BILL_DATE);
        int serial = ThreadLocalRandom.current().nextInt(1, 10_000);
        return "EBG-%s-%04d".formatted(date, serial);
    }
}
