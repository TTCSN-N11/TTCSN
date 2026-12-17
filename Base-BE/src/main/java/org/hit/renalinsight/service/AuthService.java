package org.hit.renalinsight.service;
import org.hit.renalinsight.repository.UserRepository;
import org.hit.renalinsight.security.jwt.JwtService;
import org.hit.renalinsight.domain.entity.*;
import org.hit.renalinsight.domain.dto.request.*;
import org.hit.renalinsight.domain.dto.response.*;
import org.hit.renalinsight.exception.ApiException;
import java.time.Clock;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;

@Service @Transactional
public class AuthService {
    private final UserRepository repository;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final Clock clock;
    public AuthService(UserRepository repository,PasswordEncoder encoder,JwtService jwt,Clock clock) {
        this.repository=repository;this.encoder=encoder;this.jwt=jwt;this.clock=clock;
    }
    public AuthResponse register(RegisterRequest request) {
        String email=request.email().trim().toLowerCase(Locale.ROOT);
        if(repository.existsByEmailIgnoreCase(email)) throw new ApiException(HttpStatus.CONFLICT,"Email is already registered");
        User user=new User(email,encoder.encode(request.password()),request.fullName().trim(),Role.USER,clock.instant());
        if(request.userType()==UserType.DOCTOR) user.requestDoctor();
        try { repository.saveAndFlush(user); }
        catch(DataIntegrityViolationException ex) { throw new ApiException(HttpStatus.CONFLICT,"Email is already registered"); }
        return user.isEnabled() ? response(user) : new AuthResponse(null,"Bearer",null,UserResponse.from(user));
    }
    // Authentication errors must commit the counter, including the fifth failure.
    @Transactional(noRollbackFor=ApiException.class)
    public AuthResponse login(LoginRequest request) {
        User user=repository.findForLogin(request.email().trim())
            .orElseThrow(()->new ApiException(HttpStatus.UNAUTHORIZED,"Invalid email or password"));
        var now=clock.instant();
        if(user.isLoginLocked(now)) throw new ApiException(HttpStatus.LOCKED,"Account is temporarily locked for 15 minutes after repeated failed sign-ins");
        if(!encoder.matches(request.password(),user.getPasswordHash())) {
            user.failedLogin(now);
            repository.saveAndFlush(user);
            if(user.isLoginLocked(now)) throw new ApiException(HttpStatus.LOCKED,"Account is temporarily locked for 15 minutes after repeated failed sign-ins");
            throw new ApiException(HttpStatus.UNAUTHORIZED,"Invalid email or password");
        }
        user.resetLoginFailures();
        if(!user.isEnabled()) throw new ApiException(HttpStatus.FORBIDDEN,user.getRequestedUserType()==UserType.DOCTOR
            ? "Doctor registration is waiting for admin approval" : "Account is disabled");
        return response(user);
    }
    @Transactional(readOnly=true)
    public UserResponse current(Long id) { return UserResponse.from(requireUser(id)); }
    @Transactional(readOnly=true)
    public User requireUser(Long id) {
        User user=repository.findById(id).orElseThrow(()->new ApiException(HttpStatus.UNAUTHORIZED,"User no longer exists"));
        if(!user.isEnabled()) throw new ApiException(HttpStatus.FORBIDDEN,"Account is disabled or awaiting approval");
        return user;
    }
    public User requireClinicalUser(Long id) {
        User user=requireUser(id);
        if(user.getRole()!=Role.USER) throw new ApiException(HttpStatus.FORBIDDEN,"This endpoint is for doctors and patients");
        return user;
    }
    public User requireDoctor(Long id) {
        User user=requireClinicalUser(id);
        if(user.getUserType()!=UserType.DOCTOR) throw new ApiException(HttpStatus.FORBIDDEN,"Only doctors can perform this action");
        return user;
    }
    public User requirePatientAccount(Long id) {
        User user=repository.findById(id).orElseThrow(()->new ApiException(HttpStatus.BAD_REQUEST,"Patient account not found"));
        if(!user.isEnabled() || user.getRole()!=Role.USER || user.getUserType()!=UserType.PATIENT || user.getRequestedUserType()!=null)
            throw new ApiException(HttpStatus.BAD_REQUEST,"Linked account must be an active patient");
        return user;
    }
    private AuthResponse response(User user) {
        JwtService.Token token=jwt.issue(user);
        return new AuthResponse(token.value(),"Bearer",token.expiresAt(),UserResponse.from(user));
    }
}
