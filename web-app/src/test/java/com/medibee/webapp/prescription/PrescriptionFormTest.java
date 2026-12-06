package com.medibee.webapp.prescription;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class PrescriptionFormTest {

    @Test
    void defaultFormInitializesWithOneEmptyItemRow() {
        PrescriptionForm form = new PrescriptionForm();
        assertNotNull(form.getItems());
        assertEquals(1, form.getItems().size());
    }

    @Test
    void formStoresClinicalFieldsAndItems() {
        PrescriptionForm form = new PrescriptionForm();
        form.setAppointmentId("44444444-4444-4444-4444-444444444444");
        form.setDiagnosisSummary("Acute Viral URI");
        form.setInvestigations("CBC, CRP");
        form.setFollowUp("After 7 days");
        form.setGeneralInstructions("Drink plenty of fluids");

        PrescriptionForm.ItemRow item = new PrescriptionForm.ItemRow();
        item.setMedicineName("Napa Extend");
        item.setDosage("665mg");
        item.setFrequency("1+0+1");
        item.setDuration("5 days");
        item.setInstructions("After meal");
        form.setItems(List.of(item));

        assertEquals("Acute Viral URI", form.getDiagnosisSummary());
        assertEquals("CBC, CRP", form.getInvestigations());
        assertEquals("After 7 days", form.getFollowUp());
        assertEquals("Drink plenty of fluids", form.getGeneralInstructions());
        assertEquals("Napa Extend", form.getItems().get(0).getMedicineName());
        assertEquals("After meal", form.getItems().get(0).getInstructions());
    }

    @Test
    void itemRowStoresDosageAndFrequency() {
        PrescriptionForm.ItemRow row = new PrescriptionForm.ItemRow();
        row.setMedicineName("Fexo");
        row.setDosage("120mg");
        row.setFrequency("0+0+1");
        row.setDuration("7 days");

        assertEquals("Fexo", row.getMedicineName());
        assertEquals("120mg", row.getDosage());
        assertEquals("0+0+1", row.getFrequency());
        assertEquals("7 days", row.getDuration());
    }
}
