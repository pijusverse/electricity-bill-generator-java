package com.electricity.billing.web;

import com.electricity.billing.model.BillRequest;
import com.electricity.billing.model.BillResponse;
import com.electricity.billing.service.BillingService;
import com.electricity.billing.service.PdfReceiptService;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

/**
 * JSON API used by the dashboard. Two endpoints:
 *
 * <ul>
 *   <li>{@code POST /api/bills/calculate} - validate + compute the bill (JSON)</li>
 *   <li>{@code POST /api/bills/pdf} - validate + compute + render the PDF receipt</li>
 * </ul>
 *
 * <p>Both endpoints recompute the bill from the raw request on every call; the
 * browser is never trusted to supply bill totals (the authoritative calculation
 * is always performed here, server-side).</p>
 */
@RestController
@RequestMapping("/api/bills")
public class BillApiController {

    private final BillingService billingService;
    private final PdfReceiptService pdfReceiptService;

    public BillApiController(BillingService billingService, PdfReceiptService pdfReceiptService) {
        this.billingService = billingService;
        this.pdfReceiptService = pdfReceiptService;
    }

    @PostMapping("/calculate")
    public BillResponse calculate(@Valid @RequestBody BillRequest request) {
        return billingService.generateBill(request);
    }

    @PostMapping("/pdf")
    public ResponseEntity<byte[]> pdf(@Valid @RequestBody BillRequest request) {
        BillResponse bill = billingService.generateBill(request);
        byte[] pdf = pdfReceiptService.generatePdf(bill);

        String filename = "electricity-bill-" + bill.billNumber() + ".pdf";
        // ContentDisposition produces a RFC 2183/5987-compliant header.
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(filename, StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
