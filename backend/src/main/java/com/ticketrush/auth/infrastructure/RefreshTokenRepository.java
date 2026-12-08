package com.ticketrush.auth.infrastructure;

import com.ticketrush.auth.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Query("select token from RefreshToken token where token.user.id = :userId and token.revokedAt is null")
    List<RefreshToken> findActiveByUserId(@Param("userId") UUID userId);
}
