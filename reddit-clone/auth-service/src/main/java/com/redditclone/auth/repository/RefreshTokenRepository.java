package com.redditclone.auth.repository;

import com.redditclone.auth.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    Optional<RefreshToken> findByToken(String token);
    Optional<RefreshToken> findByUserIdAndIsRevokedFalse(Long userId);
    List<RefreshToken> findAllByUserIdAndIsRevokedFalse(Long userId);
    void deleteByUserId(Long userId);
}
