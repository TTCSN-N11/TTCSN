package org.hit.renalinsight.service;
import org.hit.renalinsight.repository.UserRepository;
import org.hit.renalinsight.domain.entity.*;
import org.hit.renalinsight.domain.dto.response.UserResponse;
import org.hit.renalinsight.base.PageResponse;
import org.hit.renalinsight.exception.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
@Service @Transactional
public class AdminService {
    private final UserRepository users; private final AuthService auth; private final PatientService patients; private final PredictionService predictions;
    public AdminService(UserRepository users,AuthService auth,PatientService patients,PredictionService predictions) {this.users=users;this.auth=auth;this.patients=patients;this.predictions=predictions;}
    private void requireAdmin(Long id) {if(auth.requireUser(id).getRole()!=Role.ADMIN) throw new ApiException(HttpStatus.FORBIDDEN,"Admin account required");}
    public PageResponse<UserResponse> accounts(Long id,int page,int size) {requireAdmin(id);return PageResponse.from(users.findAll(PatientService.page(page,size)).map(UserResponse::from));}
    private User target(Long id) {
        User user=users.findById(id).orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"Account not found"));
        if(user.getRole()==Role.ADMIN) throw new ApiException(HttpStatus.BAD_REQUEST,"The configured admin cannot be modified here");
        return user;
    }
    public UserResponse review(Long adminId,Long id,boolean approved) {
        requireAdmin(adminId);User user=target(id);
        if(user.getRequestedUserType()!=UserType.DOCTOR) throw new ApiException(HttpStatus.CONFLICT,"No pending doctor registration");
        user.reviewDoctor(approved);
        users.saveAndFlush(user);
        if(!approved) patients.self(id);
        return UserResponse.from(user);
    }
    public UserResponse enabled(Long adminId,Long id,boolean enabled) {
        requireAdmin(adminId);User user=target(id);
        if(user.getRequestedUserType()!=null) throw new ApiException(HttpStatus.CONFLICT,"Review doctor registration first");
        user.setEnabled(enabled);return UserResponse.from(users.save(user));
    }
    public UserResponse type(Long adminId,Long id,UserType type) {
        requireAdmin(adminId);User user=target(id);
        if(user.getRequestedUserType()!=null) throw new ApiException(HttpStatus.CONFLICT,"Use the doctor review action first");
        if(type==UserType.PATIENT && user.getUserType()==UserType.DOCTOR && patients.ownsDoctorRecords(id)) throw new ApiException(HttpStatus.CONFLICT,"Doctor owns patient records; cannot change type");
        user.changeType(type);users.saveAndFlush(user);
        if(type==UserType.PATIENT && user.isEnabled()) patients.self(id);
        return UserResponse.from(user);
    }
    public AdminStats stats(Long id,org.hit.renalinsight.domain.dto.request.PredictionFilter filter) {requireAdmin(id);return new AdminStats(users.count(),users.countByRequestedUserType(UserType.DOCTOR),predictions.globalSummary(filter),predictions.recentUsage());}
    public record AdminStats(long accounts,long pendingDoctors,org.hit.renalinsight.domain.dto.response.PredictionSummaryResponse predictions,java.util.List<PredictionService.UsageDay> dailyUsage) {}
}
