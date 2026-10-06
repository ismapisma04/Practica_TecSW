package edu.uclm.esi.tysweb.beusu.dao;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import edu.uclm.esi.tysweb.beusu.model.User;
import java.util.Optional;

@Repository
public interface UserDao extends JpaRepository<User, String> {
    // Al extender de JpaRepository, heredas automáticamente métodos como save(), findById(), etc.
    Optional<User> findByEmail(String email);
    Optional<User> findByConfirmationToken(String token);
    Optional<User> findByPasswordResetToken(String token);
    Optional<User> findBySessionToken(String token);
}