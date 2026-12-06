package com.medibee.patientmedicalservice.prescription;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Lightweight, dependency-free A4 PDF 1.4 renderer matching MediBee's clinical E-Prescription layout.
 */
@Component
public class PrescriptionPdfRenderer {

    private static final int PAGE_WIDTH = 595;
    private static final int PAGE_HEIGHT = 842;
    private static final int MARGIN = 44;
    private static final int LEFT_COL_X = MARGIN;
    private static final int LEFT_COL_WIDTH = 155;
    private static final int DIVIDER_X = MARGIN + LEFT_COL_WIDTH + 14;
    private static final int RIGHT_COL_X = DIVIDER_X + 18;
    private static final int RIGHT_COL_WIDTH = PAGE_WIDTH - MARGIN - RIGHT_COL_X;
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneOffset.UTC);

    public byte[] render(PrescriptionResponse rx) {
        StringBuilder stream = new StringBuilder();

        int y = PAGE_HEIGHT - 54;
        String doctorHeading = rx.doctorName() != null ? rx.doctorName() : "Attending Physician";
        drawText(stream, "/F2", 16, LEFT_COL_X, y, doctorHeading);
        drawText(stream, "/F2", 10, PAGE_WIDTH - MARGIN - 140, y, "Date: " + DATE_FORMAT.format(rx.issuedAt()));
        drawText(stream, "/F1", 10, PAGE_WIDTH - MARGIN - 140, y - 15, "Ref: " + valueOrDash(rx.referenceCode()));

        y -= 18;
        if (rx.doctorQualifications() != null) {
            drawText(stream, "/F1", 10, LEFT_COL_X, y, rx.doctorQualifications());
            y -= 13;
        }
        if (rx.doctorDepartment() != null) {
            drawText(stream, "/F1", 10, LEFT_COL_X, y, rx.doctorDepartment());
            y -= 13;
        }
        if (rx.hospitalName() != null) {
            drawText(stream, "/F1", 10, LEFT_COL_X, y, rx.hospitalName());
            y -= 13;
        }
        if (rx.doctorBmdcNumber() != null) {
            drawText(stream, "/F1", 9, LEFT_COL_X, y, "BMDC Reg. No - " + rx.doctorBmdcNumber());
            y -= 13;
        }

        int patientBarTop = Math.min(y - 10, PAGE_HEIGHT - 120);
        drawHorizontalLine(stream, MARGIN, PAGE_WIDTH - MARGIN, patientBarTop);
        String patientSummary = "Patient Name: " + valueOrDash(rx.patientName())
                + "     Gender: " + valueOrDash(rx.patientGender())
                + "     Age: " + valueOrDash(rx.patientAge())
                + (rx.patientWeight() != null ? "     Weight: " + rx.patientWeight() : "");
        drawText(stream, "/F1", 10, MARGIN, patientBarTop - 17, patientSummary);
        int patientBarBottom = patientBarTop - 27;
        drawHorizontalLine(stream, MARGIN, PAGE_WIDTH - MARGIN, patientBarBottom);

        int bodyTop = patientBarBottom - 24;
        int leftY = renderLeftColumn(stream, rx, bodyTop);
        int rightY = renderRightColumn(stream, rx, bodyTop);
        int bodyBottom = Math.max(80, Math.min(leftY, rightY) - 10);
        drawVerticalLine(stream, DIVIDER_X, bodyTop + 8, bodyBottom);

        byte[] contentBytes = stream.toString().getBytes(StandardCharsets.US_ASCII);

        List<String> objects = List.of(
                "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
                "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
                "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + PAGE_WIDTH + " " + PAGE_HEIGHT
                        + "] /Contents 4 0 R /Resources << /Font << /F1 5 0 R /F2 6 0 R >> >> >>\nendobj\n",
                "4 0 obj\n<< /Length " + contentBytes.length + " >>\nstream\n"
                        + new String(contentBytes, StandardCharsets.US_ASCII) + "endstream\nendobj\n",
                "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n",
                "6 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >>\nendobj\n");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeAscii(out, "%PDF-1.4\n");
        List<Integer> offsets = new ArrayList<>();
        for (String obj : objects) {
            offsets.add(out.size());
            writeAscii(out, obj);
        }

        int xrefStart = out.size();
        writeAscii(out, "xref\n0 " + (objects.size() + 1) + "\n");
        writeAscii(out, "0000000000 65535 f \n");
        for (int offset : offsets) {
            writeAscii(out, String.format("%010d 00000 n \n", offset));
        }
        writeAscii(out, "trailer\n<< /Size " + (objects.size() + 1) + " /Root 1 0 R >>\n");
        writeAscii(out, "startxref\n" + xrefStart + "\n%%EOF\n");
        return out.toByteArray();
    }

    private int renderLeftColumn(StringBuilder stream, PrescriptionResponse rx, int startY) {
        int y = startY;
        if (!rx.chiefComplaints().isEmpty()) {
            drawText(stream, "/F2", 11, LEFT_COL_X, y, "Chief Complaints:");
            y -= 15;
            for (String complaint : rx.chiefComplaints()) {
                for (String line : wrapText("- " + complaint, 26)) {
                    drawText(stream, "/F1", 9, LEFT_COL_X, y, line);
                    y -= 13;
                }
            }
            y -= 8;
        }
        if (!rx.investigations().isEmpty()) {
            drawText(stream, "/F2", 11, LEFT_COL_X, y, "Investigation:");
            y -= 15;
            for (String inv : rx.investigations()) {
                for (String line : wrapText("- " + inv, 26)) {
                    drawText(stream, "/F1", 9, LEFT_COL_X, y, line);
                    y -= 13;
                }
            }
            y -= 8;
        }
        if (rx.diagnosisSummary() != null && !rx.diagnosisSummary().isBlank()) {
            drawText(stream, "/F2", 11, LEFT_COL_X, y, "Assessment:");
            y -= 15;
            for (String line : wrapText(rx.diagnosisSummary(), 26)) {
                drawText(stream, "/F1", 9, LEFT_COL_X, y, line);
                y -= 13;
            }
        }
        return y;
    }

    private int renderRightColumn(StringBuilder stream, PrescriptionResponse rx, int startY) {
        int y = startY;
        drawText(stream, "/F2", 16, RIGHT_COL_X, y, "Rx");
        y -= 24;

        int idx = 1;
        for (PrescriptionItem item : rx.items()) {
            String title = idx + ". " + item.medicineName() + " " + item.dosage();
            for (String line : wrapText(title, 54)) {
                drawText(stream, "/F2", 11, RIGHT_COL_X, y, line);
                y -= 14;
            }
            String details = item.frequency()
                    + (item.instructions() != null ? "   " + item.instructions() : "")
                    + "   " + item.duration();
            for (String line : wrapText(details, 60)) {
                drawText(stream, "/F1", 9, RIGHT_COL_X, y, line);
                y -= 13;
            }
            y -= 4;
            drawHorizontalLine(stream, RIGHT_COL_X, RIGHT_COL_X + RIGHT_COL_WIDTH, y + 2);
            y -= 12;
            idx++;
        }

        if (rx.followUp() != null && !rx.followUp().isBlank()) {
            y -= 4;
            drawText(stream, "/F2", 11, RIGHT_COL_X, y, "Follow-up within: " + rx.followUp());
            y -= 16;
        }
        if (rx.generalInstructions() != null && !rx.generalInstructions().isBlank()) {
            for (String line : wrapText("Advice: " + rx.generalInstructions().replace('\n', ' '), 60)) {
                drawText(stream, "/F1", 9, RIGHT_COL_X, y, line);
                y -= 13;
            }
        }
        return y;
    }

    private List<String> wrapText(String text, int maxChars) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        List<String> lines = new ArrayList<>();
        String[] words = text.trim().split("\\s+");
        StringBuilder current = new StringBuilder();
        for (String word : words) {
            if (current.isEmpty()) {
                current.append(word);
            } else if (current.length() + 1 + word.length() <= maxChars) {
                current.append(' ').append(word);
            } else {
                lines.add(current.toString());
                current = new StringBuilder(word);
            }
        }
        if (!current.isEmpty()) {
            lines.add(current.toString());
        }
        return lines;
    }

    private void drawText(StringBuilder stream, String font, int size, int x, int y, String text) {
        stream.append("BT\n").append(font).append(' ').append(size).append(" Tf\n")
                .append(x).append(' ').append(y).append(" Td\n(")
                .append(escapePdfText(text)).append(") Tj\nET\n");
    }

    private void drawHorizontalLine(StringBuilder stream, int x1, int x2, int y) {
        stream.append("q\n0.6 w\n0.82 0.87 0.84 RG\n")
                .append(x1).append(' ').append(y).append(" m\n")
                .append(x2).append(' ').append(y).append(" l\nS\nQ\n");
    }

    private void drawVerticalLine(StringBuilder stream, int x, int y1, int y2) {
        stream.append("q\n0.6 w\n0.85 0.90 0.87 RG\n")
                .append(x).append(' ').append(y1).append(" m\n")
                .append(x).append(' ').append(y2).append(" l\nS\nQ\n");
    }

    private String valueOrDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    private String escapePdfText(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if (ch == '\\' || ch == '(' || ch == ')') {
                sb.append('\\').append(ch);
            } else if (ch >= 32 && ch <= 126) {
                sb.append(ch);
            } else {
                sb.append(' ');
            }
        }
        return sb.toString();
    }

    private void writeAscii(ByteArrayOutputStream out, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.US_ASCII);
        out.write(bytes, 0, bytes.length);
    }
}
