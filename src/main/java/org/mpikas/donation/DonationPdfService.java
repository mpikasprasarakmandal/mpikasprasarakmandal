
package org.mpikas.donation;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDPageContentStream.AppendMode;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.color.PDColor;
import org.apache.pdfbox.pdmodel.graphics.color.PDDeviceRGB;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
public class DonationPdfService {

    private static final String TRUST_NAME =
            "Mohammad Paigambar Islamiya Krida Aarogya and Shikshan Prasarak Mandal";

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd MMM yyyy");

    private static final float MARGIN = 38;
    private static final float ROW_HEIGHT = 27;
    private static final float BOTTOM_LIMIT = 55;

    private static final PDColor GREEN = rgb(18, 59, 45);
    private static final PDColor LIGHT_GREEN = rgb(238, 246, 241);
    private static final PDColor WHITE = rgb(255, 255, 255);
    private static final PDColor TEXT = rgb(37, 49, 42);
    private static final PDColor MUTED = rgb(100, 112, 105);
    private static final PDColor BORDER = rgb(210, 223, 215);
    private static final PDColor SUCCESS = rgb(26, 116, 68);
    private static final PDColor PENDING = rgb(153, 96, 0);
    private static final PDColor FAILED = rgb(181, 47, 53);

    private static final String[] SUMMARY_HEADERS = {
            "Donation ID", "Date", "Donor Name",
            "Amount (Rs.)", "Payment Status"
    };

    private static final float[] SUMMARY_WIDTHS = {
            65, 150, 300, 125, 125
    };

    private static final String[] DETAIL_HEADERS = {
            "ID", "Donor Name", "Email", "Phone",
            "Address", "City", "State", "PIN",
            "PAN", "Amount", "Status"
    };

    private static final float[] DETAIL_WIDTHS = {
            28, 80, 115, 68, 115, 55,
            72, 42, 48, 65, 77
    };

    public byte[] generateStatement(List<Donation> donations)
            throws IOException {

        List<Donation> records = donations == null
                ? List.of() : donations;

        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {

            PDType1Font regular = new PDType1Font(
                    Standard14Fonts.FontName.HELVETICA);

            PDType1Font bold = new PDType1Font(
                    Standard14Fonts.FontName.HELVETICA_BOLD);

            PDRectangle pageSize = new PDRectangle(
                    PDRectangle.A4.getHeight(),
                    PDRectangle.A4.getWidth());

            float pageWidth = pageSize.getWidth();

            long received = records.stream()
                    .filter(this::isSuccessful)
                    .mapToLong(this::safeAmount)
                    .sum();

            long pendingAmount = records.stream()
                    .filter(d -> isStatus(d, "PENDING"))
                    .mapToLong(this::safeAmount)
                    .sum();

            long pendingCount = records.stream()
                    .filter(d -> isStatus(d, "PENDING"))
                    .count();

            long successCount = records.stream()
                    .filter(this::isSuccessful)
                    .count();

            // PAGE 1 AND CONTINUATION PAGES:
            // Account statement and transaction history.
            PDPage page = new PDPage(pageSize);
            document.addPage(page);

            PDPageContentStream content =
                    new PDPageContentStream(document, page);

            float y = drawStatementHeader(
                    document, content, bold, regular, pageWidth, records.size());

            drawSummaryCards(content, bold, regular, MARGIN, y,
                    records.size(), received, pendingCount);

            y -= 91;

            drawTableHeader(content, bold, MARGIN, y,
                    SUMMARY_HEADERS, SUMMARY_WIDTHS);

            y -= ROW_HEIGHT;

            int rowIndex = 0;
            int statementPageCount = 1;

            for (Donation donation : records) {

                if (y - ROW_HEIGHT < BOTTOM_LIMIT) {
                    content.close();

                    page = new PDPage(pageSize);
                    document.addPage(page);

                    content = new PDPageContentStream(document, page);
                    statementPageCount++;

                    y = drawContinuationHeader(
                            document, content, bold, regular,
                            pageWidth, "ACCOUNT STATEMENT");

                    drawTableHeader(content, bold, MARGIN, y,
                            SUMMARY_HEADERS, SUMMARY_WIDTHS);

                    y -= ROW_HEIGHT;
                }

                String donationDate = donation.getCreatedAt() == null
                        ? "Not provided"
                        : donation.getCreatedAt().format(DATE);

                String[] values = {
                        donation.getId() == null
                                ? "Not provided"
                                : donation.getId().toString(),
                        donationDate,
                        safe(donation.getFullName()),
                        formatAmount(safeAmount(donation)),
                        safe(donation.getPaymentStatus())
                };

                drawRow(content, regular, bold, MARGIN, y,
                        SUMMARY_WIDTHS, values, rowIndex,
                        donation.getPaymentStatus(), true);

                y -= ROW_HEIGHT;
                rowIndex++;
            }

            // Keep totals with the transactions when possible.
            if (y - 65 < BOTTOM_LIMIT) {
                content.close();

                page = new PDPage(pageSize);
                document.addPage(page);
                statementPageCount++;

                content = new PDPageContentStream(document, page);

                y = drawContinuationHeader(
                        document, content, bold, regular,
                        pageWidth, "ACCOUNT STATEMENT SUMMARY");
            }

            y -= 8;
            drawLine(content, MARGIN, y,
                    pageWidth - MARGIN, y, BORDER);

            y -= 24;

            drawText(content, bold, 11, MARGIN, y,
                    "TOTAL AMOUNT RECEIVED", GREEN);

            drawTextRight(content, bold, 13,
                    pageWidth - MARGIN, y,
                    "Rs. " + formatAmount(received), SUCCESS);

            y -= 20;

            drawText(content, regular, 8, MARGIN, y,
                    "Successful payments: " + successCount
                            + " | Pending records: " + pendingCount,
                    MUTED);

            y -= 14;

            drawText(content, regular, 8, MARGIN, y,
                    "Pending amount: Rs. " + formatAmount(pendingAmount)
                            + " (excluded from received funds)",
                    MUTED);

            y -= 14;

            drawText(content, regular, 8, MARGIN, y,
                    "Only VERIFIED, SUCCESS, or SUCCESSFUL records count as received.",
                    MUTED);

            content.close();

            // DONOR DETAILS REGISTER:
            // Separate pages make contact details easier to read.
            page = new PDPage(pageSize);
            document.addPage(page);

            content = new PDPageContentStream(document, page);

            y = drawDetailsHeader(document, content, bold, regular, pageWidth);

            drawTableHeader(content, bold, MARGIN, y,
                    DETAIL_HEADERS, DETAIL_WIDTHS);

            y -= ROW_HEIGHT;

            int detailIndex = 0;

            for (Donation donation : records) {

                if (y - ROW_HEIGHT < BOTTOM_LIMIT) {
                    content.close();

                    page = new PDPage(pageSize);
                    document.addPage(page);

                    content = new PDPageContentStream(document, page);

                    y = drawContinuationHeader(
                            document, content, bold, regular,
                            pageWidth, "DONOR DETAILS REGISTER");

                    drawTableHeader(content, bold, MARGIN, y,
                            DETAIL_HEADERS, DETAIL_WIDTHS);

                    y -= ROW_HEIGHT;
                }

                String[] values = {
                        donation.getId() == null
                                ? "Not provided"
                                : donation.getId().toString(),
                        safe(donation.getFullName()),
                        safe(donation.getEmail()),
                        safe(donation.getPhone()),
                        safe(donation.getAddress()),
                        safe(donation.getCity()),
                        safe(donation.getState()),
                        safe(donation.getPincode()),
                        safe(donation.getPan()),
                        formatAmount(safeAmount(donation)),
                        safe(donation.getPaymentStatus())
                };

                drawRow(content, regular, bold, MARGIN, y,
                        DETAIL_WIDTHS, values, detailIndex,
                        donation.getPaymentStatus(), false);

                y -= ROW_HEIGHT;
                detailIndex++;
            }

            content.close();

            // Add consistent, accurate page numbers to every page.
            int totalPages = document.getNumberOfPages();

            for (int i = 0; i < totalPages; i++) {
                PDPage currentPage = document.getPage(i);

                try (PDPageContentStream footer =
                             new PDPageContentStream(
                                     document,
                                     currentPage,
                                     AppendMode.APPEND,
                                     true,
                                     true)) {

                    drawFooter(footer, regular, pageWidth,
                            i + 1, totalPages);
                }
            }

            document.save(output);
            return output.toByteArray();
        }
    }

    /**
     * Creates a single-donation PDF receipt. The controller must call this
     * method only after independently confirming that the donation is verified.
     */
    public byte[] generateDonationReceipt(Donation donation) throws IOException {
        if (donation == null) {
            throw new IllegalArgumentException("Donation record is required.");
        }

        String status = safe(donation.getPaymentStatus()).toUpperCase();
        if (!("VERIFIED".equals(status) || "SUCCESS".equals(status)
                || "SUCCESSFUL".equals(status))) {
            throw new IllegalArgumentException(
                    "A receipt can only be generated for a verified donation.");
        }

        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {

            PDType1Font regular = new PDType1Font(
                    Standard14Fonts.FontName.HELVETICA);
            PDType1Font bold = new PDType1Font(
                    Standard14Fonts.FontName.HELVETICA_BOLD);
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            try (PDPageContentStream c = new PDPageContentStream(document, page)) {
                float pageWidth = page.getMediaBox().getWidth();
                float left = 42;
                float right = pageWidth - 42;
                float width = right - left;

                // Trust header with the supplied logo.
                c.setNonStrokingColor(GREEN);
                c.addRect(0, 730, pageWidth, 112);
                c.fill();
                drawTrustLogo(document, c, left, 752, 62, 62);
                float headerTextX = left + 76;
                drawText(c, bold, 18, headerTextX, 807, "DONATION RECEIPT", WHITE);
                drawText(c, regular, 10, headerTextX, 785,
                        "M.P.I.K.A. & S. Prasarak Mandal", WHITE);
                drawText(c, regular, 8, headerTextX, 768,
                        "Mohammad Paigambar Islamiya Krida Aarogya and Shikshan Prasarak Mandal", WHITE);
                drawText(c, regular, 8, headerTextX, 750,
                        "OFFICIAL DONATION RECORD", rgb(220, 236, 227));

                // Reference strip
                float y = 699;
                c.setNonStrokingColor(LIGHT_GREEN);
                c.addRect(left, y - 19, width, 39);
                c.fill();
                drawText(c, bold, 9, left + 12, y + 5,
                        "RECEIPT / REFERENCE ID", MUTED);
                String reference = safe(donation.getReferenceId());
                if (reference.length() > 29) reference = reference.substring(0, 29);
                drawTextRight(c, bold, 10, right - 12, y + 5, reference, GREEN);
                drawText(c, regular, 8, left + 12, y - 8,
                        "Issued " + (donation.getCreatedAt() == null ? "date not available" : donation.getCreatedAt().format(DATE_TIME)), MUTED);

                // Donor details table
                y = 645;
                drawText(c, bold, 11, left, y, "DONOR DETAILS", GREEN);
                y -= 15;
                float labelWidth = 112;
                float rowHeight = 25;
                String[][] donorRows = {
                        {"Full name", safe(donation.getFullName())},
                        {"Email address", safe(donation.getEmail())},
                        {"Phone number", safe(donation.getPhone())},
                        {"Address", safe(donation.getAddress())},
                        {"City", safe(donation.getCity())},
                        {"State", safe(donation.getState())},
                        {"PIN code", safe(donation.getPincode())}
                };
                for (int i = 0; i < donorRows.length; i++) {
                    float rowY = y - (i * rowHeight);
                    if (i % 2 == 0) {
                        c.setNonStrokingColor(rgb(247, 249, 247));
                        c.addRect(left, rowY - 11, width, 24);
                        c.fill();
                    }
                    drawText(c, bold, 8, left + 10, rowY + 2, donorRows[i][0], MUTED);
                    String value = donorRows[i][1];
                    int maxChars = i == 3 ? 64 : 72;
                    if (value.length() > maxChars) value = value.substring(0, maxChars - 1) + "…";
                    drawText(c, regular, 9, left + labelWidth, rowY + 2, value, TEXT);
                    drawLine(c, left, rowY - 11, right, rowY - 11, BORDER);
                }

                // Donation details table
                y -= donorRows.length * rowHeight + 13;
                drawText(c, bold, 11, left, y, "DONATION DETAILS", GREEN);
                y -= 15;
                String recorded = donation.getCreatedAt() == null
                        ? "Not provided" : donation.getCreatedAt().format(DATE_TIME);
                String[][] donationRows = {
                        {"Date recorded", recorded},
                        {"Payment status", "VERIFIED"},
                        {"Receipt reference", reference}
                };
                for (int i = 0; i < donationRows.length; i++) {
                    float rowY = y - (i * rowHeight);
                    if (i % 2 == 0) {
                        c.setNonStrokingColor(rgb(247, 249, 247));
                        c.addRect(left, rowY - 11, width, 24);
                        c.fill();
                    }
                    drawText(c, bold, 8, left + 10, rowY + 2, donationRows[i][0], MUTED);
                    drawText(c, bold, 9, left + labelWidth, rowY + 2,
                            donationRows[i][1], i == 1 ? SUCCESS : TEXT);
                    drawLine(c, left, rowY - 11, right, rowY - 11, BORDER);
                }

                // Amount received panel
                y -= donationRows.length * rowHeight + 16;
                c.setNonStrokingColor(LIGHT_GREEN);
                c.addRect(left, y - 35, width, 48);
                c.fill();
                drawText(c, bold, 10, left + 13, y - 5, "TOTAL AMOUNT RECEIVED", GREEN);
                drawTextRight(c, bold, 19, right - 13, y - 7,
                        "Rs. " + formatAmount(safeAmount(donation)), SUCCESS);

                // Accuracy and retention note
                float noteY = 105;
                drawLine(c, left, noteY + 15, right, noteY + 15, BORDER);
                drawText(c, regular, 8, left, noteY,
                        "This receipt records a donation marked as verified by the trust.", MUTED);
                drawText(c, regular, 8, left, noteY - 13,
                        "Please retain this receipt for your records.", MUTED);
                drawText(c, regular, 8, left, noteY - 26,
                        "This document does not by itself certify eligibility for any tax deduction.", MUTED);
                drawLine(c, left, 49, right, 49, BORDER);
                drawText(c, regular, 7, left, 34,
                        "MPIKAS | Official donation receipt", MUTED);
                drawTextRight(c, regular, 7, right, 34,
                        "Generated: " + LocalDateTime.now().format(DATE_TIME), MUTED);
            }

            document.save(output);
            return output.toByteArray();
        }
    }

    /** Loads the trust logo from src/main/resources/static/image/trust-logo.png. */
    private void drawTrustLogo(
            PDDocument document,
            PDPageContentStream content,
            float x, float y, float width, float height) throws IOException {

        try (InputStream input = getClass().getResourceAsStream(
                "/static/image/trust-logo.png")) {
            if (input == null) {
                throw new IOException(
                        "Trust logo not found at classpath:/static/image/trust-logo.png. "
                                + "Check src/main/resources/static/image/trust-logo.png.");
            }

            byte[] imageBytes = input.readAllBytes();
            PDImageXObject logo = PDImageXObject.createFromByteArray(
                    document, imageBytes, "trust-logo.png");
            content.drawImage(logo, x, y, width, height);
        }
    }

    private float drawStatementHeader(
            PDDocument document,
            PDPageContentStream c,
            PDType1Font bold,
            PDType1Font regular,
            float pageWidth,
            int totalRecords) throws IOException {

        c.setNonStrokingColor(GREEN);
        c.addRect(0, 575, pageWidth, 20);
        c.fill();

        drawTrustLogo(document, c, MARGIN, 510, 42, 42);
        float y = 555;

        drawText(c, bold, 17, MARGIN + 52, y,
                "DONATION ACCOUNT STATEMENT", GREEN);

        y -= 25;

        drawText(c, bold, 10, MARGIN + 52, y,
                TRUST_NAME, TEXT);

        y -= 16;

        drawText(c, regular, 8, MARGIN + 52, y,
                "Generated: " + LocalDateTime.now().format(DATE_TIME),
                MUTED);

        y -= 14;

        drawText(c, regular, 8, MARGIN + 52, y,
                "Total donation records: " + totalRecords,
                MUTED);

        return y - 23;
    }

    private float drawDetailsHeader(
            PDDocument document,
            PDPageContentStream c,
            PDType1Font bold,
            PDType1Font regular,
            float pageWidth) throws IOException {

        c.setNonStrokingColor(GREEN);
        c.addRect(0, 575, pageWidth, 20);
        c.fill();

        drawTrustLogo(document, c, MARGIN, 510, 42, 42);
        float y = 555;

        drawText(c, bold, 16, MARGIN + 52, y,
                "DONOR DETAILS REGISTER", GREEN);

        y -= 23;

        drawText(c, bold, 9, MARGIN + 52, y,
                TRUST_NAME, TEXT);

        y -= 15;

        drawText(c, regular, 8, MARGIN + 52, y,
                "Donor information collected through the donation form",
                MUTED);

        y -= 13;

        drawText(c, regular, 8, MARGIN + 52, y,
                "Generated: " + LocalDateTime.now().format(DATE_TIME),
                MUTED);

        return y - 20;
    }

    private float drawContinuationHeader(
            PDDocument document,
            PDPageContentStream c,
            PDType1Font bold,
            PDType1Font regular,
            float pageWidth,
            String heading) throws IOException {

        c.setNonStrokingColor(GREEN);
        c.addRect(0, 575, pageWidth, 20);
        c.fill();

        drawTrustLogo(document, c, MARGIN, 510, 42, 42);
        float y = 555;

        drawText(c, bold, 14, MARGIN + 52, y,
                heading + " - CONTINUED", GREEN);

        y -= 20;

        drawText(c, regular, 8, MARGIN + 52, y,
                TRUST_NAME, MUTED);

        y -= 14;

        drawText(c, regular, 8, MARGIN + 52, y,
                "Generated: " + LocalDateTime.now().format(DATE_TIME),
                MUTED);

        return y - 20;
    }

    private void drawSummaryCards(
            PDPageContentStream c,
            PDType1Font bold,
            PDType1Font regular,
            float x,
            float y,
            int total,
            long received,
            long pendingCount) throws IOException {

        float width = 190;
        float height = 45;
        float gap = 15;

        drawCard(c, bold, x, y, width, height,
                "TOTAL RECORDS", String.valueOf(total), GREEN);

        drawCard(c, bold, x + width + gap, y, width, height,
                "MONEY RECEIVED",
                "Rs. " + formatAmount(received), SUCCESS);

        drawCard(c, bold, x + (width + gap) * 2, y,
                width, height, "PENDING DONATIONS",
                pendingCount + " records", PENDING);
    }

    private void drawCard(
            PDPageContentStream c,
            PDType1Font bold,
            float x,
            float y,
            float width,
            float height,
            String label,
            String value,
            PDColor accent) throws IOException {

        c.setNonStrokingColor(LIGHT_GREEN);
        c.addRect(x, y - height, width, height);
        c.fill();

        c.setNonStrokingColor(accent);
        c.addRect(x, y - height, 3, height);
        c.fill();

        drawText(c, bold, 7, x + 9, y - 13, label, MUTED);
        drawText(c, bold, 12, x + 9, y - 32, value, accent);
    }

    private void drawTableHeader(
            PDPageContentStream c,
            PDType1Font bold,
            float x,
            float y,
            String[] headers,
            float[] widths) throws IOException {

        float tableWidth = sum(widths);

        c.setNonStrokingColor(GREEN);
        c.addRect(x, y - 17, tableWidth, ROW_HEIGHT);
        c.fill();

        float columnX = x + 4;

        for (int i = 0; i < headers.length; i++) {
            drawText(c, bold, 7, columnX, y,
                    headers[i], WHITE);
            columnX += widths[i];
        }
    }

    private void drawRow(
            PDPageContentStream c,
            PDType1Font regular,
            PDType1Font bold,
            float x,
            float y,
            float[] widths,
            String[] values,
            int index,
            String status,
            boolean summary) throws IOException {

        float tableWidth = sum(widths);

        c.setNonStrokingColor(
                index % 2 == 0 ? WHITE : LIGHT_GREEN);

        c.addRect(x, y - 17, tableWidth, ROW_HEIGHT);
        c.fill();

        drawLine(c, x, y - 17,
                x + tableWidth, y - 17, BORDER);

        float columnX = x + 4;

        for (int i = 0; i < values.length; i++) {
            float fontSize = summary ? 8 : 7;
            int maxLength = Math.max(
                    5, (int) (widths[i] / (fontSize * 0.53f)));

            PDColor color = TEXT;
            PDType1Font font = regular;

            if (summary && i == 3) {
                font = bold;
            }

            if (i == values.length - 1) {
                font = bold;
                color = statusColor(status);
            }

            drawText(c, font, fontSize, columnX, y - 8,
                    shorten(values[i], maxLength), color);

            columnX += widths[i];
        }
    }

    private void drawFooter(
            PDPageContentStream c,
            PDType1Font regular,
            float pageWidth,
            int pageNumber,
            int totalPages) throws IOException {

        drawLine(c, MARGIN, 30,
                pageWidth - MARGIN, 30, BORDER);

        drawText(c, regular, 7, MARGIN, 18,
                "MPIKAS | Confidential donor information", MUTED);

        drawTextRight(c, regular, 7,
                pageWidth - MARGIN, 18,
                "Page " + pageNumber + " of " + totalPages, MUTED);
    }

    private void drawText(
            PDPageContentStream c,
            PDType1Font font,
            float size,
            float x,
            float y,
            String text,
            PDColor color) throws IOException {

        c.beginText();
        c.setNonStrokingColor(color);
        c.setFont(font, size);
        c.newLineAtOffset(x, y);
        c.showText(safe(text));
        c.endText();
    }

    private void drawTextRight(
            PDPageContentStream c,
            PDType1Font font,
            float size,
            float rightX,
            float y,
            String text,
            PDColor color) throws IOException {

        String value = safe(text);
        float width = font.getStringWidth(value) / 1000f * size;

        drawText(c, font, size, rightX - width, y, value, color);
    }

    private void drawLine(
            PDPageContentStream c,
            float x1,
            float y1,
            float x2,
            float y2,
            PDColor color) throws IOException {

        c.setStrokingColor(color);
        c.setLineWidth(0.5f);
        c.moveTo(x1, y1);
        c.lineTo(x2, y2);
        c.stroke();
    }

    private boolean isSuccessful(Donation d) {
        if (d == null || d.getPaymentStatus() == null) {
            return false;
        }

        String status = d.getPaymentStatus();
        return status.equalsIgnoreCase("VERIFIED")
                || status.equalsIgnoreCase("SUCCESS")
                || status.equalsIgnoreCase("SUCCESSFUL");
    }

    private boolean isStatus(Donation d, String status) {
        return d != null && d.getPaymentStatus() != null
                && d.getPaymentStatus().equalsIgnoreCase(status);
    }

    private long safeAmount(Donation d) {
        return d == null || d.getAmount() == null
                ? 0 : d.getAmount();
    }

    private String formatAmount(long amount) {
        return String.format("%,d", amount);
    }

    private PDColor statusColor(String status) {
        if (status == null) {
            return MUTED;
        }

        if (status.equalsIgnoreCase("VERIFIED")
                || status.equalsIgnoreCase("SUCCESS")
                || status.equalsIgnoreCase("SUCCESSFUL")) {
            return SUCCESS;
        }

        if (status.equalsIgnoreCase("FAILED")
                || status.equalsIgnoreCase("CANCELLED")) {
            return FAILED;
        }

        if (status.equalsIgnoreCase("PENDING")) {
            return PENDING;
        }

        return MUTED;
    }

    private float sum(float[] values) {
        float total = 0;
        for (float value : values) {
            total += value;
        }
        return total;
    }

    private String shorten(String value, int maxLength) {
        if (value == null) {
            return "Not provided";
        }

        if (value.length() <= maxLength) {
            return value;
        }

        return value.substring(0, Math.max(1, maxLength - 3)) + "...";
    }

    private String safe(String value) {
        if (value == null || value.isBlank()) {
            return "Not provided";
        }

        return value
                .replace('\u20B9', 'R')
                .replace('\u2013', '-')
                .replace('\u2014', '-')
                .replace('\u2019', '\'')
                .replace('\u2018', '\'')
                .replace('\u201C', '"')
                .replace('\u201D', '"')
                .replaceAll("[^\\x20-\\x7E]", "?");
    }

    private static PDColor rgb(int red, int green, int blue) {
        return new PDColor(
                new float[]{
                        red / 255f,
                        green / 255f,
                        blue / 255f
                },
                PDDeviceRGB.INSTANCE);
    }
}