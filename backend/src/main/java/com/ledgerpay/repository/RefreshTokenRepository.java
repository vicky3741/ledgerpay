package com.ledgerpay.repository;

import com.ledgerpay.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    // token + its user in ONE query (we need the user's role for the new JWT)
    @Query("select t from RefreshToken t join fetch t.user where t.tokenHash = :hash")
    Optional<RefreshToken> findByTokenHashWithUser(@Param("hash") String hash);

    // "log out everywhere": one UPDATE for all of a user's active tokens
    @Modifying
    @Query("update RefreshToken t set t.revoked = true, t.updatedAt = :now " +
            "where t.user.id = :userId and t.revoked = false")
    int revokeAllForUser(@Param("userId") Long userId, @Param("now") Instant now);
}