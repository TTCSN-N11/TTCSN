package org.hit.renalinsight.repository;
import org.hit.renalinsight.domain.entity.PatientRecord;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface PatientRepository extends JpaRepository<PatientRecord,Long> {
    Page<PatientRecord> findByOwnerId(Long id,Pageable page);
    Page<PatientRecord> findByPatientAccountId(Long id,Pageable page);
    Optional<PatientRecord> findByOwnerIdAndSelfAssessmentTrue(Long id);
    boolean existsByOwnerIdAndPatientCode(Long id,String code);
    long countByOwnerIdAndSelfAssessmentFalse(Long id);
}
