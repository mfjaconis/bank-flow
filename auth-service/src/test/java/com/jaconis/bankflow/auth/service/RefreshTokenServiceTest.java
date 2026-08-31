package com.jaconis.bankflow.auth.service;

import com.jaconis.bankflow.auth.entity.RefreshToken;
import com.jaconis.bankflow.auth.entity.User;
import com.jaconis.bankflow.auth.exception.InvalidRefreshTokenException;
import com.jaconis.bankflow.auth.repository.RefreshTokenRepository;
import com.jaconis.bankflow.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    private static final long REFRESH_EXPIRATION_MS = 604_800_000L;

    @Mock
    RefreshTokenRepository refreshTokenRepository;

    @Mock
    UserRepository userRepository;

    RefreshTokenService refreshTokenService;

    @BeforeEach
    void setUp() {
        refreshTokenService = new RefreshTokenService(
                refreshTokenRepository,
                userRepository,
                REFRESH_EXPIRATION_MS
        );
    }

    @Test
    void issue_persistsHashedToken() {
        UUID userId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        User user = new User();
        ReflectionTestUtils.setField(user, "id", userId);

        String raw = refreshTokenService.issue(user);

        assertNotNull(raw);
        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(captor.capture());
        RefreshToken saved = captor.getValue();
        assertEquals(userId, saved.getUserId());
        assertEquals(RefreshTokenService.hash(raw), saved.getTokenHash());
        assertNotEquals(raw, saved.getTokenHash());
    }

    @Test
    void revokeAndGetUser_ok_revokesTokenAndReturnsUser() {
        UUID userId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        String raw = "refresh-token-value";
        RefreshToken token = new RefreshToken(
                RefreshTokenService.hash(raw),
                userId,
                Instant.now().plusSeconds(3600)
        );
        User user = new User();
        ReflectionTestUtils.setField(user, "id", userId);

        when(refreshTokenRepository.findByTokenHashAndRevokedAtIsNull(RefreshTokenService.hash(raw)))
                .thenReturn(Optional.of(token));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        User result = refreshTokenService.revokeAndGetUser(raw);

        assertEquals(userId, result.getId());
        assertNotNull(token.getRevokedAt());
        verify(refreshTokenRepository).save(token);
    }

    @Test
    void revokeAndGetUser_whenUnknownToken_throws() {
        when(refreshTokenRepository.findByTokenHashAndRevokedAtIsNull(any()))
                .thenReturn(Optional.empty());

        assertThrows(InvalidRefreshTokenException.class,
                () -> refreshTokenService.revokeAndGetUser("unknown"));
    }

    @Test
    void revokeAndGetUser_whenExpired_throws() {
        String raw = "expired-token";
        RefreshToken token = new RefreshToken(
                RefreshTokenService.hash(raw),
                UUID.randomUUID(),
                Instant.now().minusSeconds(60)
        );
        when(refreshTokenRepository.findByTokenHashAndRevokedAtIsNull(RefreshTokenService.hash(raw)))
                .thenReturn(Optional.of(token));

        assertThrows(InvalidRefreshTokenException.class,
                () -> refreshTokenService.revokeAndGetUser(raw));

        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void revokeAllForUser_ok_delegatesToRepository() {
        UUID userId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        when(refreshTokenRepository.revokeAllActiveByUserId(eq(userId), any(Instant.class))).thenReturn(3);

        int revoked = refreshTokenService.revokeAllForUser(userId);

        assertEquals(3, revoked);
        verify(refreshTokenRepository).revokeAllActiveByUserId(eq(userId), any(Instant.class));
    }
}
