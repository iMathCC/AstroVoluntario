package com.astrovoluntario.repository;

import com.astrovoluntario.entity.Papel;
import com.astrovoluntario.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    // lower() é a expressão do índice único ux_users_email_lower
    @Query("SELECT u FROM User u WHERE lower(u.email) = lower(:email)")
    Optional<User> findByEmailIgnoreCase(String email);

    @Query("SELECT count(u) > 0 FROM User u WHERE lower(u.email) = lower(:email)")
    boolean existsByEmailIgnoreCase(String email);

    boolean existsByRole(Papel role);

    @Modifying
    @Query("UPDATE User u SET u.versaoToken = u.versaoToken + 1 WHERE u.email = :email")
    void aumentarVersaoToken(String email);
}
