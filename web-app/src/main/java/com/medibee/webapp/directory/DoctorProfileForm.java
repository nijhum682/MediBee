package com.medibee.webapp.directory;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public class DoctorProfileForm {

    private UUID departmentId;

    @Size(max = 120, message = "Specialization must be at most 120 characters.")
    private String specialization;

    @Size(max = 120, message = "Title must be at most 120 characters.")
    private String title;

    @Size(max = 255, message = "Qualifications must be at most 255 characters.")
    private String qualifications;

    @Size(max = 1000, message = "Bio must be at most 1000 characters.")
    private String bio;

    @Min(value = 0, message = "Experience years cannot be negative.")
    @Max(value = 80, message = "Experience years must be at most 80.")
    private Integer experienceYears;

    @Size(max = 80, message = "Consultation room must be at most 80 characters.")
    private String consultationRoom;

    @Min(value = 0, message = "Consultation fee cannot be negative.")
    @Max(value = 100000, message = "Consultation fee must be at most 100000.")
    private Integer consultationFee;

    private boolean published = true;

    public UUID getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(UUID departmentId) {
        this.departmentId = departmentId;
    }

    public String getSpecialization() {
        return specialization;
    }

    public void setSpecialization(String specialization) {
        this.specialization = specialization;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getQualifications() {
        return qualifications;
    }

    public void setQualifications(String qualifications) {
        this.qualifications = qualifications;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public Integer getExperienceYears() {
        return experienceYears;
    }

    public void setExperienceYears(Integer experienceYears) {
        this.experienceYears = experienceYears;
    }

    public String getConsultationRoom() {
        return consultationRoom;
    }

    public void setConsultationRoom(String consultationRoom) {
        this.consultationRoom = consultationRoom;
    }

    public Integer getConsultationFee() {
        return consultationFee;
    }

    public void setConsultationFee(Integer consultationFee) {
        this.consultationFee = consultationFee;
    }

    public boolean isPublished() {
        return published;
    }

    public void setPublished(boolean published) {
        this.published = published;
    }
}
