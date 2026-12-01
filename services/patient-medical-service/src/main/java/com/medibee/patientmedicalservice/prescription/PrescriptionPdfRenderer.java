package com.medibee.patientmedicalservice.prescription;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Lightweight, dependency-free PDF 1.4 renderer matching MediBee's clinical prescription layout.
 */
@Component
public class PrescriptionPdfRenderer {

    private static final int PAGE_WIDTH = 612;
    private static final int SIDE_MARGIN = 50;
    private static final int HEADING_Y = 755;
    private static final int FIRST_LINE_Y = HEADING_Y - 20;
    private static final int LINE_STEP = 15;
    private static final String DIVIDER = "------------------------------------------------------------------------";
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMMM, yyyy").withZone(ZoneOffset.UTC);

    public byte[] render(PrescriptionResponse rx) {
        List<String> lines = buildLines(rx);
        StringBuilder stream = new StringBuilder();
        StringBuilder dividers = new StringBuilder("q\n0.7 w\n[3 2] 0 d\n");
        String doctorHeading = rx.doctorName() != null ? rx.doctorName() : "Attending Physician";
        stream.append("BT\n/F1 15 Tf\n").append(SIDE_MARGIN).append(' ').append(HEADING_Y)
                .append(" Td\n(").append(escapePdfText(doctorHeading)).append(") Tj\n");
        stream.append("/F1 10 Tf\n0 ").append(FIRST_LINE_Y - HEADING_Y).append(" Td\n");
        int y = FIRST_LINE_Y;
        for (String line : lines) {
            if (DIVIDER.equals(line)) {
                int dividerY = y + 3;
                dividers.append(SIDE_MARGIN).append(' ').append(dividerY).append(" m\n")
                        .append(PAGE_WIDTH - SIDE_MARGIN).append(' ').append(dividerY).append(" l\nS\n");
            } else {
                stream.append("(").append(escapePdfText(line)).append(") Tj\n");
            }
            stream.append("0 -").append(LINE_STEP).append(" Td\n");
            y -= LINE_STEP;
        }
        stream.append("ET\n").append(dividers).append("Q\n");
        byte[] contentBytes = stream.toString().getBytes(StandardCharsets.US_ASCII);

        List<String> objects = List.of(
                "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
                "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
                "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + PAGE_WIDTH
                        + " 792] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>\nendobj\n",
                "4 0 obj\n<< /Length " + contentBytes.length + " >>\nstream\n"
                        + new String(contentBytes, StandardCharsets.US_ASCII) + "endstream\nendobj\n",
                "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n");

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

    private List<String> buildLines(PrescriptionResponse rx) {
        List<String> lines = new ArrayList<>();
        if (rx.doctorQualifications() != null) {
            lines.add(rx.doctorQualifications());
        }
        if (rx.doctorDepartment() != null) {
            lines.add(rx.doctorDepartment());
        }
        lines.add(rx.hospitalName());
        if (rx.doctorBmdcNumber() != null) {
            lines.add("BMDC Reg. No - " + rx.doctorBmdcNumber());
        }
        lines.add("Date: " + DATE_FORMAT.format(rx.issuedAt()) + "   |   Ref: " + rx.referenceCode());
        lines.add(DIVIDER);
        lines.add("Patient Name: " + valueOrDash(rx.patientName())
                + "   |   Gender: " + valueOrDash(rx.patientGender())
                + "   |   Age: " + valueOrDash(rx.patientAge()));
        lines.add(DIVIDER);

        if (!rx.chiefComplaints().isEmpty()) {
            lines.add("Chief Complaints:");
            for (String complaint : rx.chiefComplaints()) {
                lines.add("  * " + complaint);
            }
        }
        if (!rx.investigations().isEmpty()) {
            lines.add("Investigation:");
            for (String inv : rx.investigations()) {
                lines.add("  * " + inv);
            }
        }

        lines.add("Rx");
        int idx = 1;
        for (PrescriptionItem item : rx.items()) {
            lines.add(idx + ". " + item.medicineName() + " " + item.dosage());
            String details = "   " + item.frequency()
                    + (item.instructions() != null ? "   " + item.instructions() : "")
                    + "   " + item.duration();
            lines.add(details);
            idx++;
        }

        if (rx.followUp() != null) {
            lines.add(DIVIDER);
            lines.add("Follow-up: " + rx.followUp());
        }
        if (rx.generalInstructions() != null) {
            lines.add("Advice");
            int adviceNumber = 1;
            for (String note : rx.generalInstructions().lines().filter(line -> !line.isBlank()).toList()) {
                lines.add(adviceNumber++ + ". " + note.strip());
            }
        }
        return lines;
    }

    private String valueOrDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    private String escapePdfText(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (char c : raw.toCharArray()) {
            if (c == '(' || c == ')' || c == '\\') {
                sb.append('\\').append(c);
            } else if (c >= 32 && c <= 126) {
                sb.append(c);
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
