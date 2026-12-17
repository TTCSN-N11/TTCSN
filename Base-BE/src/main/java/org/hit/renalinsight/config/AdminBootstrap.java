package org.hit.renalinsight.config;
import org.hit.renalinsight.domain.entity.*;
import org.hit.renalinsight.repository.UserRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.util.Locale;
@Component
public class AdminBootstrap implements ApplicationRunner {
    private final UserRepository users;private final PasswordEncoder encoder;private final Clock clock;private final String email;private final String password;
    public AdminBootstrap(UserRepository users,PasswordEncoder encoder,Clock clock,
        @Value("${application.admin.email:admin@renal.local}") String email,@Value("${application.admin.password:}") String password) {
        this.users=users;this.encoder=encoder;this.clock=clock;this.email=email.trim().toLowerCase(Locale.ROOT);this.password=password;
    }
    @Override @Transactional public void run(ApplicationArguments args) {
        var admins=users.findByRole(Role.ADMIN);
        if(admins.size()>1 || admins.size()==1 && !admins.get(0).getEmail().equalsIgnoreCase(email)) throw new IllegalStateException("Only the configured admin account is allowed");
        if(!admins.isEmpty()) return;
        if(password.isBlank() || password.length()<8) throw new IllegalStateException("Set ADMIN_PASSWORD (at least 8 characters) before first startup");
        if(users.existsByEmailIgnoreCase(email)) throw new IllegalStateException("Configured admin email is already used by a user");
        users.save(new User(email,encoder.encode(password),"Administrator",Role.ADMIN,clock.instant()));
    }
}
