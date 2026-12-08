package com.fashionapp.auth.repository;

import com.fashionapp.auth.entity.Token;
import com.fashionapp.auth.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

@Repository
public interface TokenRepository extends JpaRepository<Token, Long> {

    Optional<Token> findByToken(String token);

    boolean existsByToken(String token);

    void deleteByToken(String token);

    void deleteByUser(User user);

    void deleteByExpiresAtBefore(Instant now);
}
