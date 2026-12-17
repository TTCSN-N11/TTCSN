package org.hit.renalinsight.repository;
import org.hit.renalinsight.domain.entity.Prediction;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.List;
public interface PredictionRepository extends JpaRepository<Prediction,Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<Prediction> {
    @Query("select p from Prediction p where (:patientId is null or p.patient.id=:patientId) and ((:doctor=true and p.patient.ownerId=:userId) or (:doctor=false and p.patient.patientAccountId=:userId))")
    Page<Prediction> visible(@Param("userId") Long userId,@Param("doctor") boolean doctor,@Param("patientId") Long patientId,Pageable page);
    @Query("select p.status,p.outcome,count(p) from Prediction p where ((:doctor=true and p.patient.ownerId=:userId) or (:doctor=false and p.patient.patientAccountId=:userId)) group by p.status,p.outcome")
    List<Object[]> summary(@Param("userId") Long userId,@Param("doctor") boolean doctor);
    @Query("select p.status,p.outcome,count(p) from Prediction p group by p.status,p.outcome")
    List<Object[]> globalSummary();
    @Query(value="select cast(created_at as date),count(*) from prediction where created_at>=:since group by cast(created_at as date) order by cast(created_at as date)",nativeQuery=true)
    List<Object[]> usageSince(@Param("since") java.time.Instant since);
}
