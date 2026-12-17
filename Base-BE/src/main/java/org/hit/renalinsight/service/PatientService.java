package org.hit.renalinsight.service;
import org.hit.renalinsight.domain.entity.*;
import org.hit.renalinsight.domain.dto.request.PatientRequest;
import org.hit.renalinsight.domain.dto.response.PatientResponse;
import org.hit.renalinsight.repository.PatientRepository;
import org.hit.renalinsight.base.PageResponse;
import org.hit.renalinsight.exception.ApiException;
import java.time.Clock;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;

@Service @Transactional
public class PatientService {
    private final PatientRepository repository; private final AuthService auth; private final Clock clock;
    public PatientService(PatientRepository repository,AuthService auth,Clock clock) {this.repository=repository;this.auth=auth;this.clock=clock;}
    public PatientResponse create(Long userId,PatientRequest request) {
        auth.requireDoctor(userId);
        if(repository.existsByOwnerIdAndPatientCode(userId,request.patientCode())) throw new ApiException(HttpStatus.CONFLICT,"Patient code already exists");
        if(request.patientAccountId()!=null) {
            User account=auth.requirePatientAccount(request.patientAccountId());
            if(account.getUserType()!=UserType.PATIENT) throw new ApiException(HttpStatus.BAD_REQUEST,"Linked account must be an active patient");
        }
        try { return PatientResponse.from(repository.saveAndFlush(new PatientRecord(userId,request.patientAccountId(),request.patientCode(),false,clock.instant()))); }
        catch(DataIntegrityViolationException ex) { throw new ApiException(HttpStatus.CONFLICT,"Patient code already exists"); }
    }
    public PatientRecord self(Long userId) {
        User user=auth.requireClinicalUser(userId);
        if(user.getUserType()!=UserType.PATIENT) throw new ApiException(HttpStatus.FORBIDDEN,"A patient account is required");
        return repository.findByOwnerIdAndSelfAssessmentTrue(userId)
            .orElseGet(()->repository.saveAndFlush(new PatientRecord(userId,userId,"SELF_"+userId,true,clock.instant())));
    }
    public PageResponse<PatientResponse> list(Long userId,int page,int size) {
        User user=auth.requireClinicalUser(userId);
        if(user.getUserType()==UserType.PATIENT) self(userId);
        Pageable pageable=page(page,size);
        return PageResponse.from((user.getUserType()==UserType.DOCTOR ? repository.findByOwnerId(userId,pageable)
            : repository.findByPatientAccountId(userId,pageable)).map(PatientResponse::from));
    }
    @Transactional(readOnly=true)
    public PatientRecord readable(Long userId,Long id) {
        User user=auth.requireClinicalUser(userId);
        if(id==null) throw new ApiException(HttpStatus.BAD_REQUEST,"Patient record ID is required");
        PatientRecord record=repository.findById(id).orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"Patient record not found"));
        boolean allowed=user.getUserType()==UserType.DOCTOR ? record.getOwnerId().equals(userId)
            : userId.equals(record.getPatientAccountId());
        if(!allowed) throw new ApiException(HttpStatus.NOT_FOUND,"Patient record not found");
        return record;
    }
    public PatientRecord writable(Long userId,Long id) {
        User user=auth.requireClinicalUser(userId);
        if(id==null && user.getUserType()==UserType.DOCTOR) throw new ApiException(HttpStatus.BAD_REQUEST,"Select a patient record before predicting");
        PatientRecord record=id==null && user.getUserType()==UserType.PATIENT ? self(userId) : readable(userId,id);
        if(!record.getOwnerId().equals(userId)) throw new ApiException(HttpStatus.FORBIDDEN,"You can only create predictions on your own records");
        return record;
    }
    public boolean ownsDoctorRecords(Long id) {return repository.countByOwnerIdAndSelfAssessmentFalse(id)>0;}
    public static Pageable page(int page,int size) {
        if(page<0 || size<1 || size>100) throw new ApiException(HttpStatus.BAD_REQUEST,"page must be >=0 and size between 1 and 100");
        return PageRequest.of(page,size,Sort.by(Sort.Direction.DESC,"createdAt"));
    }
}
