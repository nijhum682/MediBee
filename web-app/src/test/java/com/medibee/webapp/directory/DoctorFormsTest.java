package com.medibee.webapp.directory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DoctorFormsTest {

    @Test
    void doctorProfileFormStoresFields() {
        UUID deptId = UUID.randomUUID();
        DoctorProfileForm form = new DoctorProfileForm();
        form.setDepartmentId(deptId);
        form.setTitle("Senior Consultant");
        form.setSpecialization("Cardiology");
        form.setQualifications("MBBS, MD");
        form.setExperienceYears(12);
        form.setConsultationFee(800);
        form.setBio("Heart specialist");
        form.setPublished(true);

        assertEquals(deptId, form.getDepartmentId());
        assertEquals("Senior Consultant", form.getTitle());
        assertEquals("Cardiology", form.getSpecialization());
        assertEquals(12, form.getExperienceYears());
        assertEquals(800, form.getConsultationFee());
        assertTrue(form.isPublished());
    }

    @Test
    void scheduleSlotFormStoresDayAndTimes() {
        ScheduleSlotForm form = new ScheduleSlotForm();
        form.setDayOfWeek(DayOfWeek.MONDAY);
        form.setStartTime(LocalTime.of(9, 0));
        form.setEndTime(LocalTime.of(13, 0));
        form.setSlotDurationMinutes(15);
        form.setMaxPatients(16);

        assertEquals(DayOfWeek.MONDAY, form.getDayOfWeek());
        assertEquals(LocalTime.of(9, 0), form.getStartTime());
        assertEquals(LocalTime.of(13, 0), form.getEndTime());
        assertEquals(15, form.getSlotDurationMinutes());
        assertEquals(16, form.getMaxPatients());
    }

    @Test
    void departmentFormStoresNameCodeAndActiveFlag() {
        DepartmentForm form = new DepartmentForm();
        form.setName("Neurology");
        form.setCode("NEURO");
        form.setDescription("Brain and nerves");
        form.setActive(false);

        assertEquals("Neurology", form.getName());
        assertEquals("NEURO", form.getCode());
        assertEquals("Brain and nerves", form.getDescription());
        assertFalse(form.isActive());
    }
}
