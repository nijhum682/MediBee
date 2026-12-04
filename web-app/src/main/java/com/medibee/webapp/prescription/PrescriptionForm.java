package com.medibee.webapp.prescription;

import java.util.ArrayList;
import java.util.List;

/**
 * Form-backing object for Doctor e-prescription issuance.
 */
public class PrescriptionForm {

    private String appointmentId;
    private String entryId;
    private String diagnosisSummary;
    private String investigations;
    private String followUp;
    private String generalInstructions;
    private List<ItemRow> items = new ArrayList<>();

    public PrescriptionForm() {
        items.add(new ItemRow());
    }

    public String getAppointmentId() { return appointmentId; }
    public void setAppointmentId(String appointmentId) { this.appointmentId = appointmentId; }

    public String getEntryId() { return entryId; }
    public void setEntryId(String entryId) { this.entryId = entryId; }

    public String getDiagnosisSummary() { return diagnosisSummary; }
    public void setDiagnosisSummary(String diagnosisSummary) { this.diagnosisSummary = diagnosisSummary; }

    public String getInvestigations() { return investigations; }
    public void setInvestigations(String investigations) { this.investigations = investigations; }

    public String getFollowUp() { return followUp; }
    public void setFollowUp(String followUp) { this.followUp = followUp; }

    public String getGeneralInstructions() { return generalInstructions; }
    public void setGeneralInstructions(String generalInstructions) { this.generalInstructions = generalInstructions; }

    public List<ItemRow> getItems() { return items; }
    public void setItems(List<ItemRow> items) { this.items = items; }

    // Convenience single-item accessors for simple test/form binding
    public String getMedicineName() { return items.isEmpty() ? null : items.get(0).getMedicineName(); }
    public void setMedicineName(String v) { ensureFirst().setMedicineName(v); }
    public String getDosage() { return items.isEmpty() ? null : items.get(0).getDosage(); }
    public void setDosage(String v) { ensureFirst().setDosage(v); }
    public String getFrequency() { return items.isEmpty() ? null : items.get(0).getFrequency(); }
    public void setFrequency(String v) { ensureFirst().setFrequency(v); }
    public String getDuration() { return items.isEmpty() ? null : items.get(0).getDuration(); }
    public void setDuration(String v) { ensureFirst().setDuration(v); }
    public String getInstructions() { return items.isEmpty() ? null : items.get(0).getInstructions(); }
    public void setInstructions(String v) { ensureFirst().setInstructions(v); }

    private ItemRow ensureFirst() {
        if (items.isEmpty()) {
            items.add(new ItemRow());
        }
        return items.get(0);
    }

    public static class ItemRow {
        private String medicineName;
        private String dosage;
        private String frequency;
        private String duration;
        private String instructions;

        public String getMedicineName() { return medicineName; }
        public void setMedicineName(String medicineName) { this.medicineName = medicineName; }

        public String getDosage() { return dosage; }
        public void setDosage(String dosage) { this.dosage = dosage; }

        public String getFrequency() { return frequency; }
        public void setFrequency(String frequency) { this.frequency = frequency; }

        public String getDuration() { return duration; }
        public void setDuration(String duration) { this.duration = duration; }

        public String getInstructions() { return instructions; }
        public void setInstructions(String instructions) { this.instructions = instructions; }
    }
}
