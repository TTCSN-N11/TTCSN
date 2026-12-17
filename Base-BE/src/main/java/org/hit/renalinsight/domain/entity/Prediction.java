package org.hit.renalinsight.domain.entity;

import org.hit.renalinsight.service.ai.AiPrediction;
import org.hit.renalinsight.domain.entity.User;
import org.hit.renalinsight.domain.dto.request.PredictionRequest;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.*;

@Entity @Table(name = "prediction")
@Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Prediction {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id") private User user;
    @Column(name = "patient_code") private String patientCode;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="patient_id") private PatientRecord patient;
    private BigDecimal bp;
    private String htn;
    private BigDecimal sg; private Integer al; private Integer su;
    private String rbc;
    private BigDecimal bu; private BigDecimal sc; private BigDecimal sod; private BigDecimal pot;
    private BigDecimal hemo; private BigDecimal wc; private BigDecimal rc;
    @Column(name="measurements_json",columnDefinition="TEXT") private String measurementsJson;
    public void setMeasurementsJson(String value) {this.measurementsJson=value;}
    private String status; private String outcome;
    @Column(name = "failure_reason") private String failureReason;
    @Column(name = "created_at") private Instant createdAt;

    public static Prediction pending(User user, PatientRecord patient, PredictionRequest r, Instant now) {
        Prediction p = new Prediction(); p.user=user; p.patient=patient; p.patientCode=patient.getPatientCode();
        p.bp=r.bp(); p.sg=r.sg(); p.al=r.al(); p.su=r.su(); p.rbc=r.rbc(); p.bu=r.bu(); p.sc=r.sc();
        p.sod=r.sod(); p.pot=r.pot(); p.hemo=r.hemo(); p.wc=r.wc(); p.rc=r.rc(); p.htn=r.htn();
        p.status="PENDING"; p.createdAt=now; return p;
    }
    public void complete(AiPrediction result) { status="COMPLETED"; outcome=result.outcome(); failureReason=null; }
    public void fail(String reason) { status="FAILED"; failureReason=reason == null ? "AI prediction failed" : reason.substring(0, Math.min(reason.length(), 500)); }
    public PredictionRequest measurements() {
        return new PredictionRequest(bp,sg,al,su,rbc,bu,sc,sod,pot,hemo,wc,rc,htn,patient.getId());
    }
}
