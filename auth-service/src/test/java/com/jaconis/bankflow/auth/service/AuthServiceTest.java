package com.jaconis.bankflow.auth.service;

import com.jaconis.bankflow.auth.client.AccountClient;
import com.jaconis.bankflow.auth.dto.AuthResponse;
import com.jaconis.bankflow.auth.dto.LoginRequest;
import com.jaconis.bankflow.auth.dto.MeResponse;
import com.jaconis.bankflow.auth.dto.RefreshRequest;
import com.jaconis.bankflow.auth.dto.RegisterRequest;
import com.jaconis.bankflow.auth.entity.User;
import com.jaconis.bankflow.auth.exception.AccountProvisioningException;
import com.jaconis.bankflow.auth.exception.EmailAlreadyRegisteredException;
import com.jaconis.bankflow.auth.exception.InvalidCredentialsException;
import com.jaconis.bankflow.auth.exception.InvalidRefreshTokenException;
import com.jaconis.bankflow.auth.exception.UserNotFoundException;
import com.jaconis.bankflow.auth.repository.UserRepository;
import com.jaconis.bankflow.auth.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    UserRepository userRepository;
    @Mock
    PasswordEncoder passwordEncoder;
    @Mock
    JwtService jwtService;
    @Mock
    RefreshTokenService refreshTokenService;
    @Mock
    AccountClient accountClient;
    @InjectMocks
    AuthService authService;

    @Test
    void register_ok_savesUserAndCreatesAccount() {
        UUID userId = UUID.fromString("22222222-2222-2222-2222-222222222222");
        UUID accountId = UUID.fromString("11111111-1111-1111-1111-111111111111");

        when(userRepository.findByEmail("a@b.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("123456")).thenReturn("encoded-hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            ReflectionTestUtils.setField(user, "id", userId);
            return user;
        });
        when(accountClient.createDefaultAccount(userId)).thenReturn(accountId);

        AuthResponse res = authService.register(new RegisterRequest("a@b.com", "123456"));

        assertEquals("User registered", res.message());
        assertEquals("a@b.com", res.email());
        assertNull(res.token());
        assertNull(res.refreshToken());
        assertEquals(accountId, res.accountId());

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User saved = userCaptor.getValue();
        assertEquals("a@b.com", saved.getEmail());
        assertEquals("encoded-hash", saved.getPassword());
        assertEquals("USER", saved.getRole());
        verify(accountClient).createDefaultAccount(userId);
    }

    @Test
    void register_whenAccountProvisioningFails_deletesUserAndThrows() {
        UUID userId = UUID.fromString("22222222-2222-2222-2222-222222222222");
        when(userRepository.findByEmail("a@b.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("123456")).thenReturn("encoded-hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            ReflectionTestUtils.setField(user, "id", userId);
            return user;
        });
        when(accountClient.createDefaultAccount(userId)).thenThrow(new AccountProvisioningException());

        assertThrows(AccountProvisioningException.class,
                () -> authService.register(new RegisterRequest("a@b.com", "123456")));

        verify(userRepository).delete(any(User.class));
    }

    @Test
    void register_whenEmailExists_throwsConflict() {
        when(userRepository.findByEmail("a@b.com")).thenReturn(Optional.of(new User()));

        assertThrows(EmailAlreadyRegisteredException.class,
                () -> authService.register(new RegisterRequest("a@b.com", "123456")));

        verify(userRepository, never()).save(any());
        verify(accountClient, never()).createDefaultAccount(any());
    }

    @Test
    void login_ok_returnsAccessAndRefreshTokens() {
        User user = new User();
        user.setEmail("a@b.com");
        user.setPassword("hash");

        when(userRepository.findByEmail("a@b.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("123456", "hash")).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("jwt-token");
        when(refreshTokenService.issue(user)).thenReturn("refresh-token");

        AuthResponse res = authService.login(new LoginRequest("a@b.com", "123456"));

        assertEquals("Login realizado com sucesso!", res.message());
        assertEquals("a@b.com", res.email());
        assertEquals("jwt-token", res.token());
        assertEquals("refresh-token", res.refreshToken());
        assertNull(res.accountId());
    }

    @Test
    void login_whenEmailNotFound_throwsUnauthorized() {
        when(userRepository.findByEmail("a@b.com")).thenReturn(Optional.empty());

        assertThrows(InvalidCredentialsException.class,
                () -> authService.login(new LoginRequest("a@b.com", "123456")));

        verify(jwtService, never()).generateToken(any());
        verify(refreshTokenService, never()).issue(any());
    }

    @Test
    void login_whenPasswordMismatch_throwsUnauthorized() {
        User user = new User();
        user.setEmail("a@b.com");
        user.setPassword("hash");

        when(userRepository.findByEmail("a@b.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("123456", "hash")).thenReturn(false);

        assertThrows(InvalidCredentialsException.class,
                () -> authService.login(new LoginRequest("a@b.com", "123456")));

        verify(jwtService, never()).generateToken(any());
        verify(refreshTokenService, never()).issue(any());
    }

    @Test
    void refresh_ok_rotatesTokens() {
        User user = new User();
        user.setEmail("a@b.com");
        when(refreshTokenService.revokeAndGetUser("old-refresh")).thenReturn(user);
        when(jwtService.generateToken(user)).thenReturn("new-jwt");
        when(refreshTokenService.issue(user)).thenReturn("new-refresh");

        AuthResponse res = authService.refresh(new RefreshRequest("old-refresh"));

        assertEquals("Token renovado com sucesso", res.message());
        assertEquals("new-jwt", res.token());
        assertEquals("new-refresh", res.refreshToken());
    }

    @Test
    void refresh_whenInvalidToken_throwsUnauthorized() {
        when(refreshTokenService.revokeAndGetUser("bad"))
                .thenThrow(new InvalidRefreshTokenException());

        assertThrows(InvalidRefreshTokenException.class,
                () -> authService.refresh(new RefreshRequest("bad")));

        verify(jwtService, never()).generateToken(any());
    }

    @Test
    void logout_ok_revokesAllRefreshTokens() {
        UUID userId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        when(userRepository.existsById(userId)).thenReturn(true);
        when(refreshTokenService.revokeAllForUser(userId)).thenReturn(2);

        var response = authService.logout(userId.toString());

        assertEquals("Logout realizado com sucesso", response.message());
        assertEquals(2, response.revokedTokens());
        verify(refreshTokenService).revokeAllForUser(userId);
    }

    @Test
    void logout_whenUserMissing_throwsUnauthorized() {
        UUID userId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        when(userRepository.existsById(userId)).thenReturn(false);

        assertThrows(UserNotFoundException.class, () -> authService.logout(userId.toString()));
        verify(refreshTokenService, never()).revokeAllForUser(any());
    }

    @Test
    void me_ok_returnsUserInfo() {
        UUID userId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        User user = new User();
        ReflectionTestUtils.setField(user, "id", userId);
        user.setEmail("a@b.com");
        user.setPassword("hash");
        user.setRole("USER");

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        MeResponse res = authService.me(userId.toString());

        assertEquals(userId, res.id());
        assertEquals("a@b.com", res.email());
        assertEquals("USER", res.role());
        assertEquals(user.getCreatedAt(), res.createdAt());
    }

    @Test
    void me_whenUserNotFound_throwsUnauthorized() {
        UUID userId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> authService.me(userId.toString()));
    }

    @Test
    void me_whenUserIdInvalid_throwsUnauthorized() {
        assertThrows(UserNotFoundException.class, () -> authService.me("not-a-uuid"));
    }

    @Test
    void emailById_ok_returnsEmailFromDatabase() {
        UUID userId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        User user = new User();
        ReflectionTestUtils.setField(user, "id", userId);
        user.setEmail("db@bankflow.local");

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        var res = authService.emailById(userId);

        assertEquals(userId, res.id());
        assertEquals("db@bankflow.local", res.email());
    }

    @Test
    void emailById_whenMissing_throwsNotFound() {
        UUID userId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> authService.emailById(userId));
    }
}
