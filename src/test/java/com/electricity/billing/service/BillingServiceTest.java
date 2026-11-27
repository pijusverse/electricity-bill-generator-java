package com.electricity.billing.service;

import com.electricity.billing.model.BillRequest;
import com.electricity.billing.model.BillResponse;
import com.electricity.billing.model.SlabLine;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies the ported tariff algorithm, including the exact test table from the
 * original mini project report (section 12) and the web specification:
 *
 * <pre>
 *   0   units -> 50      (fixed charge only)
 *   100 units -> 350
 *   101 units -> 355
 *   200 units -> 850
 *   201 units -> 857
 *   250 units -> 1200
 * </pre>
 */
class BillingServiceTest {

    private final BillingService service = new BillingService();

    private static BillRequest request(int units) {
        return new BillRequest("Pijus Kanti Ghorai", "27600124138", "Berhampore, WB", "2026-11", units,
                null, null);
    }

    @ParameterizedTest(name = "{0} units -> total {1}")
    @CsvSource({
            "0,     50.00",
            "1,     53.00",
            "100,   350.00",
            "101,   355.00",
            "150,   600.00",
            "200,   850.00",
            "201,   857.00",
            "250,   1200.00",
            "300,   1550.00",
            "100000, 699450.00"
    })
    @DisplayName("Required calculation table and extra boundaries")
    void requiredCalculationTable(int units, double expectedTotal) {
        BillResponse bill = service.generateBill(request(units));
        assertThat(bill.totalAmount()).isEqualTo(expectedTotal);
    }

    @ParameterizedTest(name = "{0} units -> energy charge {1}")
    @CsvSource({
            "0,     0.00",
            "100,   300.00",
            "101,   305.00",
            "200,   800.00",
            "201,   807.00",
            "250,   1150.00"
    })
    @DisplayName("Energy charge equals slab sum (fixed charge excluded)")
    void energyChargeBreakdown(int units, double expectedEnergy) {
        BillResponse bill = service.generateBill(request(units));
        assertThat(bill.energyCharge()).isEqualTo(expectedEnergy);
        assertThat(bill.fixedCharge()).isEqualTo(50.00);
    }

    @Test
    @DisplayName("250 units produce the full three-slab progressive breakdown")
    void slabBreakdownFor250Units() {
        BillResponse bill = service.generateBill(request(250));
        List<SlabLine> slabs = bill.slabs();

        assertThat(slabs).hasSize(3);
        assertThat(slabs.get(0)).isEqualTo(new SlabLine("First 100 units", 100, 3.00, 300.00));
        assertThat(slabs.get(1)).isEqualTo(new SlabLine("Next 100 units (above 100)", 100, 5.00, 500.00));
        assertThat(slabs.get(2)).isEqualTo(new SlabLine("Above 200 units", 50, 7.00, 350.00));
        assertThat(bill.totalAmount()).isEqualTo(1200.00);
    }

    @Test
    @DisplayName("Zero units still produce the fixed charge and no slab rows")
    void zeroUnitsBill() {
        BillResponse bill = service.generateBill(request(0));
        assertThat(bill.slabs()).isEmpty();
        assertThat(bill.energyCharge()).isEqualTo(0.00);
        assertThat(bill.totalAmount()).isEqualTo(50.00);
        assertThat(bill.totalInWords()).isEqualTo("Rupees Fifty Only");
    }

    @Test
    @DisplayName("Receipt metadata: bill number, month default, consumer trimming")
    void receiptMetadata() {
        BillResponse bill = service.generateBill(new BillRequest(
                "  Sk Md Nur Alam  ", "27600124149", null, null, 250, null, null));

        assertThat(bill.consumerName()).isEqualTo("Sk Md Nur Alam");
        assertThat(bill.consumerNumber()).isEqualTo("27600124149");
        assertThat(bill.billNumber()).matches("EBG-\\d{8}-\\d{4}");
        assertThat(bill.billingMonth()).matches("\\d{4}-(0[1-9]|1[0-2])");
        assertThat(bill.generatedAt()).isNotBlank();
        assertThat(bill.totalInWords()).isEqualTo("Rupees One Thousand Two Hundred Only");
    }

    @Test
    @DisplayName("Client-supplied receipt identifiers are reused when well-formed")
    void reuseClientIdentifiers() {
        BillRequest req = new BillRequest("Dipraj Singha", "27600124161", "", "2026-01", 100,
                null, null);
        BillResponse first = service.generateBill(req);
        BillResponse again = service.generateBill(new BillRequest(
                "Dipraj Singha", "27600124161", "", "2026-01", 100,
                first.billNumber(), first.generatedAt()));

        assertThat(again.billNumber()).isEqualTo(first.billNumber());
        assertThat(again.generatedAt()).isEqualTo(first.generatedAt());
    }

    @Test
    @DisplayName("Slab computation is O(1) and handles the upper bound")
    void maxUnitsAccepted() {
        BillResponse bill = service.generateBill(request(BillingService.MAX_UNITS));
        assertThat(bill.units()).isEqualTo(100000);
        assertThat(bill.slabs()).hasSize(3);
        assertThat(bill.slabs().get(2).units()).isEqualTo(99800);
        assertThat(bill.totalAmount()).isEqualTo(699450.00);
    }

    @Test
    @DisplayName("Service-level guard rejects negative units (defense in depth)")
    void negativeUnitsRejectedByService() {
        assertThatThrownBy(() -> service.generateBill(request(-1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("whole number");
        assertThatThrownBy(() -> service.generateBill(request(BillingService.MAX_UNITS + 1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
