package com.electricity.billing.web;

import com.electricity.billing.service.BillingService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end web layer tests: validation on the backend, the authoritative
 * server-side calculation and the PDF endpoint.
 */
@SpringBootTest
@AutoConfigureMockMvc
class BillApiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private static String validBody(int units) {
        return """
                {
                  "consumerName": "Muhammad Imran Khan",
                  "consumerNumber": "27600124204",
                  "address": "Babupara, Krishnanagar",
                  "billingMonth": "2026-11",
                  "units": %d
                }
                """.formatted(units);
    }

    @Test
    @DisplayName("POST /api/bills/calculate returns the server-computed bill (250 units)")
    void calculateValidBill() throws Exception {
        mockMvc.perform(post("/api/bills/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody(250)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.billNumber").isNotEmpty())
                .andExpect(jsonPath("$.units").value(250))
                .andExpect(jsonPath("$.slabs.length()").value(3))
                .andExpect(jsonPath("$.slabs[0].amount").value(300.0))
                .andExpect(jsonPath("$.slabs[1].amount").value(500.0))
                .andExpect(jsonPath("$.slabs[2].amount").value(350.0))
                .andExpect(jsonPath("$.energyCharge").value(1150.0))
                .andExpect(jsonPath("$.fixedCharge").value(50.0))
                .andExpect(jsonPath("$.totalAmount").value(1200.0))
                .andExpect(jsonPath("$.totalInWords").value("Rupees One Thousand Two Hundred Only"));
    }

    @Test
    @DisplayName("Negative units are rejected with a field error")
    void negativeUnitsRejected() throws Exception {
        mockMvc.perform(post("/api/bills/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody(-5)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.units").value("Units cannot be negative"));
    }

    @Test
    @DisplayName("Non-integer units (250.5) are rejected, never truncated")
    void decimalUnitsRejected() throws Exception {
        mockMvc.perform(post("/api/bills/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"consumerName":"Test Consumer","consumerNumber":"C-100",
                                 "billingMonth":"2026-11","units":250.5}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Units must be a whole number. Decimal or non-numeric values are not allowed."))
                .andExpect(jsonPath("$.fieldErrors.units").value("Units must be a whole number"));
    }

    @Test
    @DisplayName("Non-numeric units are rejected")
    void textUnitsRejected() throws Exception {
        mockMvc.perform(post("/api/bills/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"consumerName":"Test Consumer","consumerNumber":"C-100",
                                 "billingMonth":"2026-11","units":"abc"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Missing consumer name is rejected with a field error")
    void missingNameRejected() throws Exception {
        mockMvc.perform(post("/api/bills/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"consumerName":"","consumerNumber":"C-100",
                                 "billingMonth":"2026-11","units":100}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.consumerName").isNotEmpty());
    }

    @Test
    @DisplayName("Missing units are rejected")
    void missingUnitsRejected() throws Exception {
        mockMvc.perform(post("/api/bills/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"consumerName":"Test Consumer","consumerNumber":"C-100"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.units").isNotEmpty());
    }

    @Test
    @DisplayName("Units above the 100000 cap are rejected")
    void excessiveUnitsRejected() throws Exception {
        mockMvc.perform(post("/api/bills/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody(100001)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.units").value("Units cannot exceed 100000"));
    }

    @Test
    @DisplayName("POST /api/bills/pdf returns a non-empty PDF document")
    void pdfReceiptDownloadable() throws Exception {
        byte[] pdf = mockMvc.perform(post("/api/bills/pdf")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody(250)))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getResponse().getContentType())
                        .isEqualTo("application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(pdf.length).isGreaterThan(1000);
        assertThat(new String(pdf, 0, 5, java.nio.charset.StandardCharsets.ISO_8859_1))
                .startsWith("%PDF");
    }

    @Test
    @DisplayName("PDF endpoint rejects invalid input too")
    void pdfEndpointValidatesInput() throws Exception {
        mockMvc.perform(post("/api/bills/pdf")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody(-1)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Dashboard page renders with tariff card")
    void dashboardRenders() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .contains("Electricity Bill Generator")
                        .contains("Tariff at a glance"));
    }
}
