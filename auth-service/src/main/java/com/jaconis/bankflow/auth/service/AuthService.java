package com.jaconis.bankflow.auth.service;

import com.jaconis.bankflow.auth.client.AccountClient;
import com.jaconis.bankflow.auth.dto.AuthResponse;
import com.jaconis.bankflow.auth.dto.LoginRequest;
import com.jaconis.bankflow.auth.dto.LogoutResponse;
import com.jaconis.bankflow.auth.dto.MeResponse;
import com.jaconis.bankflow.auth.dto.RefreshRequest;
import com.jaconis.bankflow.auth.dto.RegisterRequest;
import com.jaconis.bankflow.auth.dto.UserEmailResponse;
import com.jaconis.bankflow.auth.entity.User;
import com.jaconis.bankflow.auth.exception.AccountProvisioningException;
import com.jaconis.bankflow.auth.exception.EmailAlreadyRegisteredException;
import com.jaconis.bankflow.auth.exception.InvalidCredentialsException;
import com.jaconis.bankflow.auth.exception.UserNotFoundException;
import com.jaconis.bankflow.auth.repository.UserRepository;
import com.jaconis.bankflow.auth.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final AccountClient accountClient;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            RefreshTokenService refreshTokenService,
            AccountClient accountClient
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.accountClient = accountClient;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        userRepository.findByEmail(request.email()).ifPresent(u -> {
            throw new EmailAlreadyRegisteredException();
        });

        User user = new User();
        user.setEmail(request.email());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole("USER");

        User saved = userRepository.save(user);

        try {
            UUID accountId = accountClient.createDefaultAccount(saved.getId());
            return new AuthResponse("User registered", saved.getEmail(), null, null, accountId);
        } catch (AccountProvisioningException ex) {
            userRepository.delete(saved);
            throw ex;
        }
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(InvalidCredentialsException::new);

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new InvalidCredentialsException();
        }

        return buildTokenResponse(user, "Login realizado com sucesso!");
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        User user = refreshTokenService.revokeAndGetUser(request.refreshToken());
        return buildTokenResponse(user, "Token renovado com sucesso");
    }

    @Transactional
    public LogoutResponse logout(String userId) {
        UUID id;
        try {
            id = UUID.fromString(userId);
        } catch (IllegalArgumentException e) {
            throw new UserNotFoundException();
        }

        if (!userRepository.existsById(id)) {
            throw new UserNotFoundException();
        }

        int revoked = refreshTokenService.revokeAllForUser(id);
        return new LogoutResponse("Logout realizado com sucesso", revoked);
    }

    public MeResponse me(String userId) {
        UUID id;
        try {
            id = UUID.fromString(userId);
        } catch (IllegalArgumentException e) {
            throw new UserNotFoundException();
        }

        User user = userRepository.findById(id)
                .orElseThrow(UserNotFoundException::new);

        return new MeResponse(user.getId(), user.getEmail(), user.getRole(), user.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public UserEmailResponse emailById(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(UserNotFoundException::new);
        return new UserEmailResponse(user.getId(), user.getEmail());
    }

    private AuthResponse buildTokenResponse(User user, String message) {
        return new AuthResponse(
                message,
                user.getEmail(),
                jwtService.generateToken(user),
                refreshTokenService.issue(user),
                null
        );
    }
}
