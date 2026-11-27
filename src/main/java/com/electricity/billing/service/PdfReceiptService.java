package com.electricity.billing.service;

import com.electricity.billing.model.BillResponse;
import com.electricity.billing.model.SlabLine;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Renders the detailed electricity bill receipt as a PDF (server-side, OpenPDF).
 *
 * <p>DejaVu Sans is bundled under src/main/resources/fonts (free license, see
 * docs) because the standard PDF base-14 fonts have no rupee glyph. Amounts are
 * always recomputed by {@link BillingService} before this service runs.</p>
 */
@Service
public class PdfReceiptService {

    private static final String COMPANY_NAME = "METRO POWER SUPPLY CO. LTD.";
    private static final String COMPANY_SUBTITLE = "Billing Section, Distribution Division";
    private static final DateTimeFormatter DISPLAY_DATE =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.ENGLISH);

    private static final float[] ITEM_COLUMNS = {46f, 18f, 18f, 18f};
    private static final float[] META_COLUMNS = {18f, 32f, 18f, 32f};

    private final BaseFont fontRegular;
    private final BaseFont fontBold;

    public PdfReceiptService() {
        try {
            byte[] regular = new ClassPathResource("fonts/DejaVuSans.ttf").getInputStream().readAllBytes();
            byte[] bold = new ClassPathResource("fonts/DejaVuSans-Bold.ttf").getInputStream().readAllBytes();
            // NOTE: the name must end in ".ttf" even when font bytes are supplied,
            // otherwise OpenPDF does not recognise it as a TrueType font.
            this.fontRegular = BaseFont.createFont("DejaVuSans.ttf", BaseFont.IDENTITY_H,
                    BaseFont.EMBEDDED, BaseFont.CACHED, regular, null);
            this.fontBold = BaseFont.createFont("DejaVuSans-Bold.ttf", BaseFont.IDENTITY_H,
                    BaseFont.EMBEDDED, BaseFont.CACHED, bold, null);
        } catch (Exception e) {
            throw new IllegalStateException("Bundled PDF fonts could not be loaded", e);
        }
    }

    /** Builds the complete receipt PDF for an already-computed bill. */
    public byte[] generatePdf(BillResponse bill) {
        Font white = font(fontBold, 14, Font.NORMAL, 0xFF, 0xFF, 0xFF);
        Font whiteSmall = font(fontRegular, 8.5f, Font.NORMAL, 0xDD, 0xE7, 0xF2);
        Font dark = font(fontRegular, 9.5f, Font.NORMAL, 0x1F, 0x2A, 0x37);
        Font muted = font(fontRegular, 8.5f, Font.NORMAL, 0x5B, 0x6B, 0x7C);
        Font bold = font(fontBold, 9.5f, Font.NORMAL, 0x1F, 0x2A, 0x37);
        Font total = font(fontBold, 11f, Font.NORMAL, 0x0B, 0x3D, 0x2C);
        Font italic = font(fontRegular, 8.5f, Font.ITALIC, 0x5B, 0x6B, 0x7C);

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 40f, 40f, 40f, 44f);
            PdfWriter.getInstance(document, out);
            document.open();

            document.add(headerBand(white, whiteSmall));
            document.add(spacing(10));
            document.add(metaTable(bill, bold, dark));
            document.add(spacing(8));
            document.add(consumerSection(bill, bold, dark));
            document.add(spacing(8));
            document.add(itemsTable(bill, bold, dark, total));
            document.add(spacing(8));
            document.add(wordsLine(bill, italic));
            document.add(spacing(10));
            document.add(noteBox(bill, muted));
            document.add(spacing(8));
            document.add(disclaimer(italic));

            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Could not generate the bill PDF", e);
        }
    }

    // ------------------------------------------------------------------
    // Sections
    // ------------------------------------------------------------------

    private PdfPTable headerBand(Font title, Font subtitle) {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(new java.awt.Color(0x0B, 0x3D, 0x2C));
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPaddingTop(12);
        cell.setPaddingBottom(12);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.addElement(centered(COMPANY_NAME, title, 0));
        cell.addElement(centered(COMPANY_SUBTITLE, subtitle, 4));
        cell.addElement(centered("ELECTRICITY BILL", title, 8));
        table.addCell(cell);
        return table;
    }

    private PdfPTable metaTable(BillResponse bill, Font label, Font value) {
        PdfPTable table = new PdfPTable(META_COLUMNS);
        table.setWidthPercentage(100);
        addMetaRow(table, label, value,
                "Bill No.", bill.billNumber(),
                "Bill Date", displayTimestamp(bill.generatedAt()));
        addMetaRow(table, label, value,
                "Billing Month", displayMonth(bill.billingMonth()),
                "Consumer No.", bill.consumerNumber());
        return table;
    }

    private PdfPTable consumerSection(BillResponse bill, Font label, Font value) {
        PdfPTable table = new PdfPTable(new float[]{16f, 84f});
        table.setWidthPercentage(100);
        addLabelValue(table, label, value, "Consumer Name", bill.consumerName());
        addLabelValue(table, label, value, "Address",
                bill.address() == null || bill.address().isBlank() ? "-" : bill.address());
        addLabelValue(table, label, value, "Units Consumed", String.valueOf(bill.units()) + " kWh");
        return table;
    }

    private PdfPTable itemsTable(BillResponse bill, Font label, Font value, Font total) {
        PdfPTable table = new PdfPTable(ITEM_COLUMNS);
        table.setWidthPercentage(100);
        table.addCell(headerCell("Description"));
        table.addCell(headerCell("Units"));
        table.addCell(headerCell("Rate"));
        table.addCell(headerCell("Amount"));

        for (SlabLine slab : bill.slabs()) {
            table.addCell(bodyCell(slab.description(), value, Element.ALIGN_LEFT));
            table.addCell(bodyCell(String.valueOf(slab.units()), value, Element.ALIGN_CENTER));
            table.addCell(bodyCell(money(slab.rate()) + " / unit", value, Element.ALIGN_CENTER));
            table.addCell(bodyCell(money(slab.amount()), value, Element.ALIGN_RIGHT));
        }

        table.addCell(bodyCell("Energy Charge (subtotal)", label, Element.ALIGN_LEFT));
        table.addCell(emptyCell());
        table.addCell(emptyCell());
        table.addCell(bodyCell(money(bill.energyCharge()), label, Element.ALIGN_RIGHT));

        table.addCell(bodyCell("Fixed Charge (standing charge)", value, Element.ALIGN_LEFT));
        table.addCell(emptyCell());
        table.addCell(emptyCell());
        table.addCell(bodyCell(money(bill.fixedCharge()), value, Element.ALIGN_RIGHT));

        // Total row: label spans the first three columns, amount is right-aligned.
        PdfPCell totalLabel = totalCell("TOTAL PAYABLE", total, Element.ALIGN_LEFT);
        totalLabel.setColspan(3);
        table.addCell(totalLabel);
        table.addCell(totalCell(money(bill.totalAmount()), total, Element.ALIGN_RIGHT));
        return table;
    }

    private Paragraph wordsLine(BillResponse bill, Font italic) {
        return new Paragraph("Amount in words: " + bill.totalInWords(), italic);
    }

    private PdfPTable noteBox(BillResponse bill, Font muted) {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        PdfPCell cell = new PdfPCell(new Phrase(
                "Tariff applied: first 100 units \u20B93.00/unit, next 100 units \u20B95.00/unit, "
                        + "above 200 units \u20B97.00/unit, fixed charge \u20B950.00. "
                        + "Bill generated on " + displayTimestamp(bill.generatedAt()) + ".", muted));
        cell.setBackgroundColor(new java.awt.Color(0xF2, 0xF6, 0xF4));
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(10);
        table.addCell(cell);
        return table;
    }

    private Paragraph disclaimer(Font italic) {
        return new Paragraph(
                "Computer-generated demonstration bill for an academic mini project. "
                        + "The tariff values are illustrative and this document is NOT a valid "
                        + "utility invoice.", italic);
    }

    // ------------------------------------------------------------------
    // Cell / formatting helpers
    // ------------------------------------------------------------------

    private PdfPCell headerCell(String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font(fontBold, 9f, Font.NORMAL,
                0xFF, 0xFF, 0xFF)));
        cell.setBackgroundColor(new java.awt.Color(0x10, 0x5A, 0x44));
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(6);
        cell.setHorizontalAlignment(Element.ALIGN_LEFT);
        return cell;
    }

    private PdfPCell bodyCell(String text, Font font, int alignment) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorder(Rectangle.BOTTOM);
        cell.setBorderColor(new java.awt.Color(0xD8, 0xDE, 0xE4));
        cell.setPadding(6);
        cell.setHorizontalAlignment(alignment);
        return cell;
    }

    private PdfPCell emptyCell() {
        PdfPCell cell = new PdfPCell(new Phrase("", regularFont(9)));
        cell.setBorder(Rectangle.BOTTOM);
        cell.setBorderColor(new java.awt.Color(0xD8, 0xDE, 0xE4));
        cell.setPadding(6);
        return cell;
    }

    private PdfPCell totalCell(String text, Font font, int alignment) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(new java.awt.Color(0xE9, 0xF5, 0xEF));
        cell.setBorder(Rectangle.BOX);
        cell.setBorderColor(new java.awt.Color(0x0B, 0x3D, 0x2C));
        cell.setPadding(8);
        cell.setHorizontalAlignment(alignment);
        return cell;
    }

    private void addMetaRow(PdfPTable table, Font label, Font value,
                            String l1, String v1, String l2, String v2) {
        addLabelValue(table, label, value, l1, v1);
        addLabelValue(table, label, value, l2, v2);
    }

    private void addLabelValue(PdfPTable table, Font label, Font value, String labelText, String valueText) {
        PdfPCell l = new PdfPCell(new Phrase(labelText, label));
        l.setBorder(Rectangle.BOTTOM);
        l.setBorderColor(new java.awt.Color(0xD8, 0xDE, 0xE4));
        l.setPadding(6);
        table.addCell(l);
        PdfPCell v = new PdfPCell(new Phrase(sanitize(valueText), value));
        v.setBorder(Rectangle.BOTTOM);
        v.setBorderColor(new java.awt.Color(0xD8, 0xDE, 0xE4));
        v.setPadding(6);
        table.addCell(v);
    }

    private static Paragraph centered(String text, Font font, float spacingBefore) {
        Paragraph p = new Paragraph(text, font);
        p.setAlignment(Element.ALIGN_CENTER);
        p.setSpacingBefore(spacingBefore);
        return p;
    }

    private static Paragraph spacing(float height) {
        Paragraph p = new Paragraph(" ");
        p.setLeading(height);
        return p;
    }

    private static String sanitize(String text) {
        if (text == null) {
            return "-";
        }
        return text.replaceAll("[\\r\\n\\t]+", " ").replaceAll("\\s{2,}", " ").trim();
    }

    /** Rupee amount with Indian grouping (3, then 2, 2, ...), e.g. 7,00,150.00 */
    private static String money(double amount) {
        String[] parts = String.format(Locale.ENGLISH, "%.2f", amount).split("\\.");
        String digits = parts[0];
        StringBuilder sb = new StringBuilder();
        int n = digits.length();
        if (n <= 3) {
            sb.append(digits);
        } else {
            sb.append(digits, n - 3, n);
            int idx = n - 3;
            while (idx > 0) {
                int start = Math.max(0, idx - 2);
                sb.insert(0, ",").insert(0, digits, start, idx);
                idx = start;
            }
        }
        return "\u20B9" + sb + "." + parts[1];
    }

    private static String displayTimestamp(String iso) {
        try {
            return OffsetDateTime.parse(iso)
                    .atZoneSameInstant(ZoneId.systemDefault())
                    .format(DISPLAY_DATE);
        } catch (Exception e) {
            return iso;
        }
    }

    private static String displayMonth(String yyyyMM) {
        try {
            return java.time.YearMonth.parse(yyyyMM)
                    .format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH));
        } catch (Exception e) {
            return yyyyMM;
        }
    }

    private Font font(BaseFont base, float size, int style, int r, int g, int b) {
        Font f = new Font(base, size, style);
        f.setColor(r, g, b);
        return f;
    }

    private Font regularFont(float size) {
        return new Font(fontRegular, size, Font.NORMAL);
    }
}
