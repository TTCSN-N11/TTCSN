package org.hit.renalinsight.service;
import org.hit.renalinsight.repository.PredictionRepository;
import org.hit.renalinsight.repository.PredictionSpecifications;
import org.hit.renalinsight.domain.dto.request.PredictionFilter;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.hit.renalinsight.service.ai.*;
import org.hit.renalinsight.domain.entity.*;
import org.hit.renalinsight.domain.dto.request.PredictionRequest;
import org.hit.renalinsight.domain.dto.response.*;
import org.hit.renalinsight.base.PageResponse;
import org.hit.renalinsight.exception.ApiException;
import jakarta.validation.Validator;
import java.time.Clock;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service @Transactional
public class PredictionService {
    public static final String DISCLAIMER="Hệ thống sử dụng Trí tuệ nhân tạo hỗ trợ sàng lọc, kết quả không thay thế hoàn toàn chỉ định và chẩn đoán chính thức từ Bác sĩ chuyên khoa Thận";
    @jakarta.persistence.PersistenceContext private jakarta.persistence.EntityManager entityManager;
    private final com.fasterxml.jackson.databind.ObjectMapper json;
    private final PredictionRepository repository;private final AuthService auth;private final PatientService patients;
    private final AIProvider ai;private final Clock clock;private final Validator validator;
    public PredictionService(PredictionRepository repository,AuthService auth,PatientService patients,AIProvider ai,Clock clock,Validator validator,com.fasterxml.jackson.databind.ObjectMapper json) {
        this.repository=repository;this.auth=auth;this.patients=patients;this.ai=ai;this.clock=clock;this.validator=validator;this.json=json;
    }
    @Transactional(readOnly=true)
    public PredictionInputsResponse inputs(Long userId) {
        auth.requireClinicalUser(userId);
        return new PredictionInputsResponse(PredictionRequest.FEATURES, PredictionRequest.FEATURES);
    }
    public PredictionResponse predict(Long userId,PredictionRequest request) {
        var errors=validator.validate(request);
        if (!errors.isEmpty()) {
            var byField = new TreeMap<String, String>();
            errors.forEach(error -> byField.putIfAbsent(error.getPropertyPath().toString(), error.getMessage()));
            var details = new StringJoiner(" · ");
            byField.forEach((field, message) -> details.add(field + ": " + message));
            throw new ApiException(HttpStatus.BAD_REQUEST, details.toString(), byField);
        }
        PatientRecord patient=patients.writable(userId,request.patientId());
        User user=auth.requireClinicalUser(userId);
        Prediction prediction=Prediction.pending(user,patient,request,clock.instant());
        try {
            prediction.setMeasurementsJson(json.writeValueAsString(request.clinicalFeatures()));
        } catch(com.fasterxml.jackson.core.JsonProcessingException ex) {throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,"Could not store clinical measurements");}
        try {prediction.complete(ai.predict(request));}
        catch(AIProviderException ex) {throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"Chưa thể dự đoán, vui lòng thử lại sau");}
        return response(repository.saveAndFlush(prediction));
    }
    private Specification<Prediction> scoped(Long userId,PredictionFilter filter) {
        User user=auth.requireClinicalUser(userId);
        if(filter.patientId()!=null) patients.readable(userId,filter.patientId());
        return PredictionSpecifications.matching(filter).and(PredictionSpecifications.visible(userId,user.getUserType()==UserType.DOCTOR));
    }
    @Transactional(readOnly=true)
    public PageResponse<PredictionResponse> history(Long userId,PredictionFilter filter,int page,int size) {
        var pageable=PatientService.page(page,size);
        var results=repository.findAll(scoped(userId,filter),PageRequest.of(page,size,
            pageable.getSort().and(Sort.by(Sort.Direction.DESC,"id"))));
        if(page>0 && page>=results.getTotalPages()) throw new ApiException(HttpStatus.BAD_REQUEST,"Page is outside the available results");
        return PageResponse.from(results.map(this::response));
    }
    @Transactional(readOnly=true)
    public byte[] exportCsv(Long userId,PredictionFilter filter) {
        var spec=scoped(userId,filter);
        if(repository.count(spec)>10000) throw new ApiException(HttpStatus.BAD_REQUEST,"CSV export supports up to 10,000 records. Narrow the filters.");
        StringBuilder csv=new StringBuilder("\uFEFFid,patientId,patientCode,createdAt,status,outcome");
        PredictionRequest.FEATURES.forEach(field->csv.append(',').append(field));
        csv.append(",disclaimer\r\n");
        int page=0;
        org.springframework.data.domain.Page<Prediction> results;
        do {
            results=repository.findAll(spec,PageRequest.of(page++,500,Sort.by("id")));
            for(var prediction:results) {
                var row=response(prediction);
                var values=new ArrayList<Object>(List.of(row.id(),row.patientId(),row.patientCode(),row.createdAt(),row.status()));
                values.add(row.outcome());
                PredictionRequest.FEATURES.forEach(field->values.add(row.measurements().get(field)));
                values.add(row.disclaimer());
                csv.append(values.stream().map(PredictionService::csvCell).collect(java.util.stream.Collectors.joining(","))).append("\r\n");
            }
        } while(results.hasNext());
        return csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }
    private static String csvCell(Object value) {
        String text=value==null?"":value.toString();
        if(text.matches("(?s)^\\s*[=+@-].*")) text="'"+text;
        return "\""+text.replace("\"","\"\"")+"\"";
    }
    @Transactional(readOnly=true)
    public PredictionResponse detail(Long userId,Long id) {
        Prediction prediction=repository.findById(id).orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"Prediction not found"));
        patients.readable(userId,prediction.getPatient().getId());
        return response(prediction);
    }
    @Transactional(readOnly=true)
    public PredictionSummaryResponse summary(Long userId,PredictionFilter filter) {return aggregate(scoped(userId,filter));}
    @Transactional(readOnly=true)
    public PredictionSummaryResponse statistics(Long userId,PredictionFilter filter) {
        auth.requireDoctor(userId);return aggregate(scoped(userId,filter));
    }
    @Transactional(readOnly=true)
    public PredictionSummaryResponse globalSummary(PredictionFilter filter) {return aggregate(PredictionSpecifications.matching(filter));}
    private PredictionSummaryResponse aggregate(Specification<Prediction> spec) {
        var cb=entityManager.getCriteriaBuilder();
        var query=cb.createTupleQuery();var root=query.from(Prediction.class);
        query.multiselect(root.get("status"),root.get("outcome"),cb.count(root));
        query.where(spec.toPredicate(root,query,cb));query.groupBy(root.get("status"),root.get("outcome"));
        long total=0,completed=0,failed=0,risk=0,normal=0;
        for(var row:entityManager.createQuery(query).getResultList()) {
            long count=row.get(2,Long.class);total+=count;
            if("COMPLETED".equals(row.get(0))) {completed+=count;if("CKD_RISK".equals(row.get(1))) risk+=count;if("NORMAL".equals(row.get(1))) normal+=count;}
            if("FAILED".equals(row.get(0))) failed+=count;
        }
        var trendQuery=cb.createTupleQuery();var trendRoot=trendQuery.from(Prediction.class);
        var day=cb.substring(trendRoot.get("createdAt").as(String.class),1,10);
        trendQuery.multiselect(day,cb.count(trendRoot)).where(spec.toPredicate(trendRoot,trendQuery,cb)).groupBy(day).orderBy(cb.asc(day));
        var usage=entityManager.createQuery(trendQuery).getResultList().stream()
            .map(row->new PredictionSummaryResponse.UsageDay(java.time.LocalDate.parse(row.get(0,String.class)),row.get(1,Long.class))).toList();
        return new PredictionSummaryResponse(total,completed,failed,risk,normal,completed==0?null:100.0*risk/completed,usage);
    }
    private PredictionResponse response(Prediction p) {
        return new PredictionResponse(p.getId(),p.getPatient().getId(),p.getPatientCode(),p.getStatus(),p.getOutcome(),p.getFailureReason(),p.getCreatedAt(),measurements(p).clinicalFeatures(),DISCLAIMER);
    }
    private PredictionRequest measurements(Prediction prediction) {
        if(prediction.getMeasurementsJson()==null) return prediction.measurements();
        try {return json.readValue(prediction.getMeasurementsJson(),PredictionRequest.class);}
        catch(com.fasterxml.jackson.core.JsonProcessingException ex) {throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,"Could not load clinical measurements");}
    }
    public record UsageDay(java.time.LocalDate date,long requests) {}
    @Transactional(readOnly=true)
    public List<UsageDay> recentUsage() {
        var today=java.time.LocalDate.now(clock);var since=today.minusDays(6);
        var counts=new LinkedHashMap<String,Long>();
        for(var row:repository.usageSince(since.atStartOfDay(java.time.ZoneOffset.UTC).toInstant())) counts.put(row[0].toString(),((Number)row[1]).longValue());
        List<UsageDay> days=new ArrayList<>();
        for(int index=0;index<7;index++) {var day=since.plusDays(index);days.add(new UsageDay(day,counts.getOrDefault(day.toString(),0L)));}
        return days;
    }
}
