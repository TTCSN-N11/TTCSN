package org.hit.renalinsight.domain.entity;
import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;

@Entity @Table(name="patient_record",uniqueConstraints=@UniqueConstraint(columnNames={"owner_id","patient_code"}))
@Getter
public class PatientRecord {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(name="owner_id",nullable=false) private Long ownerId;
    @Column(name="patient_account_id") private Long patientAccountId;
    @Column(name="patient_code",nullable=false,length=80) private String patientCode;
    @Column(name="self_assessment",nullable=false) private boolean selfAssessment;
    @Column(name="created_at",nullable=false) private Instant createdAt;
    protected PatientRecord() {}
    public PatientRecord(Long ownerId,Long patientAccountId,String code,boolean self,Instant now) {
        this.ownerId=ownerId;this.patientAccountId=patientAccountId;this.patientCode=code;this.selfAssessment=self;this.createdAt=now;
    }
}
