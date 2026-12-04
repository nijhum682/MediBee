package com.medibee.patientmedicalservice.prescription;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "prescription_items")
public class PrescriptionItemEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "prescription_id", nullable = false)
    private PrescriptionEntity prescription;

    @Column(name = "medicine_name", nullable = false, length = 150)
    private String medicineName;

    @Column(nullable = false, length = 100)
    private String dosage;

    @Column(nullable = false, length = 100)
    private String frequency;

    @Column(nullable = false, length = 100)
    private String duration;

    @Column(length = 500)
    private String instructions;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected PrescriptionItemEntity() {
    }

    public static PrescriptionItemEntity fromDomain(PrescriptionEntity parent, PrescriptionItem item) {
        PrescriptionItemEntity entity = new PrescriptionItemEntity();
        entity.id = item.id();
        entity.prescription = parent;
        entity.medicineName = item.medicineName();
        entity.dosage = item.dosage();
        entity.frequency = item.frequency();
        entity.duration = item.duration();
        entity.instructions = item.instructions();
        entity.sortOrder = item.sortOrder();
        return entity;
    }

    public PrescriptionItem toDomain() {
        return new PrescriptionItem(id, medicineName, dosage, frequency, duration, instructions, sortOrder);
    }
}
