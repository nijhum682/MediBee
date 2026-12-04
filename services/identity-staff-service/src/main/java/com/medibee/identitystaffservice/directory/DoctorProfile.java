package com.medibee.identitystaffservice.directory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "doctor_profiles")
public class DoctorProfile {

    @Id
    private UUID doctorId;

    @Column
    private UUID departmentId;

    @Column(length = 120)
    private String title;

    @Column(length = 255)
    private String qualifications;

    @Column(length = 1000)
    private String bio;

    @Column
    private Integer experienceYears;

    @Column(length = 80)
    private String consultationRoom;

    @Column
    private Integer consultationFee;

    @Column(nullable = false)
    private boolean published;

    @Column(nullable = false)
    private Instant updatedAt;

    protected DoctorProfile() {
    }

    public DoctorProfile(
            UUID doctorId,
            UUID departmentId,
            String title,
            String qualifications,
            String bio,
            Integer experienceYears,
            String consultationRoom,
            Integer consultationFee,
            boolean published,
            Instant updatedAt) {
        this.doctorId = doctorId;
        this.departmentId = departmentId;
        this.title = title;
        this.qualifications = qualifications;
        this.bio = bio;
        this.experienceYears = experienceYears;
        this.consultationRoom = consultationRoom;
        this.consultationFee = consultationFee;
        this.published = published;
        this.updatedAt = updatedAt;
    }

    public UUID getDoctorId() {
        return doctorId;
    }

    public UUID getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(UUID departmentId) {
        this.departmentId = departmentId;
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

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
