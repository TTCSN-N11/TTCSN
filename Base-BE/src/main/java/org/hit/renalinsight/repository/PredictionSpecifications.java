package org.hit.renalinsight.repository;

import org.hit.renalinsight.domain.dto.request.PredictionFilter;
import org.hit.renalinsight.domain.entity.Prediction;
import org.springframework.data.jpa.domain.Specification;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;

public final class PredictionSpecifications {
    private PredictionSpecifications() {}
    public static Specification<Prediction> matching(PredictionFilter f) {
        return (root,query,cb)->{
            var conditions=new ArrayList<Predicate>();
            if(f.patientId()!=null) conditions.add(cb.equal(root.get("patient").get("id"),f.patientId()));
            if(f.patientCode()!=null) conditions.add(cb.equal(root.get("patientCode"),f.patientCode()));
            if(f.from()!=null) conditions.add(cb.greaterThanOrEqualTo(root.get("createdAt"),f.from()));
            if(f.to()!=null) conditions.add(cb.lessThan(root.get("createdAt"),f.to()));
            if(f.outcome()!=null) conditions.add(cb.equal(root.get("outcome"),f.outcome()));
            if(f.status()!=null) conditions.add(cb.equal(root.get("status"),f.status()));
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }
    public static Specification<Prediction> visible(Long userId, boolean doctor) {
        return (root,query,cb)->cb.equal(root.get("patient").get(doctor?"ownerId":"patientAccountId"),userId);
    }
}
