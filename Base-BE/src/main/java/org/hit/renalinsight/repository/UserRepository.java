package org.hit.renalinsight.repository;
import org.hit.renalinsight.domain.entity.*;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface UserRepository extends JpaRepository<User,Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from User u where lower(u.email)=lower(:email)")
    Optional<User> findForLogin(@org.springframework.data.repository.query.Param("email") String email);
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    List<User> findByRole(Role role);
    long countByRequestedUserType(UserType type);
}
