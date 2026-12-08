package com.ticketrush.auth.application;

import com.ticketrush.auth.RefreshToken;
import com.ticketrush.auth.api.dto.LoginRequest;
import com.ticketrush.auth.api.dto.RefreshRequest;
import com.ticketrush.auth.api.dto.RegisterRequest;
import com.ticketrush.auth.api.dto.TokenPairResponse;
import com.ticketrush.auth.api.dto.UserResponse;
import com.ticketrush.auth.infrastructure.RefreshTokenRepository;
import com.ticketrush.common.exception.EmailAlreadyExistsException;
import com.ticketrush.common.exception.InvalidCredentialsException;
import com.ticketrush.common.exception.InvalidTokenException;
import com.ticketrush.common.exception.ResourceNotFoundException;
import com.ticketrush.common.exception.RoleNotFoundException;
import com.ticketrush.common.exception.UserDisabledException;
import com.ticketrush.rbac.Role;
import com.ticketrush.rbac.RoleName;
import com.ticketrush.rbac.RoleRepository;
import com.ticketrush.users.User;
import com.ticketrush.users.UserRepository;
import io.jsonwebtoken.Claims;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.Locale;

@Service
@Transactional
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TokenHasher tokenHasher;
    private final Clock clock;

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            TokenHasher tokenHasher,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.tokenHasher = tokenHasher;
        this.clock = clock;
    }

    public UserResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyExistsException();
        }

        Role customerRole = roleRepository.findByName(RoleName.CUSTOMER.name())
                .orElseThrow(() -> new RoleNotFoundException(RoleName.CUSTOMER.name()));

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFullName(request.fullName());
        user.setStatus("ACTIVE");
        user.setRoles(new HashSet<>(java.util.Set.of(customerRole)));

        return UserResponse.from(userRepository.save(user));
    }

    public TokenPairResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(normalizeEmail(request.email()))
                .orElseThrow(InvalidCredentialsException::new);

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        ensureActive(user);

        return issueTokens(user);
    }

    public TokenPairResponse refresh(RefreshRequest request) {
        Claims claims = jwtService.validate(request.refreshToken(), TokenType.REFRESH);
        String tokenHash = tokenHasher.hash(request.refreshToken());
        RefreshToken stored = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new InvalidTokenException("Refresh token is not recognized"));

        Instant now = clock.instant();
        if (stored.getRevokedAt() != null) {
            revokeAllForUser(stored.getUser(), now);
            throw new InvalidTokenException("Refresh token has already been rotated");
        }
        if (!stored.getExpiresAt().isAfter(now)) {
            throw new InvalidTokenException("Refresh token has expired");
        }

        User user = stored.getUser();
        if (!jwtService.userId(claims).equals(user.getId())) {
            throw new InvalidTokenException("Refresh token subject mismatch");
        }
        ensureActive(user);

        IssuedToken newAccess = jwtService.issueAccessToken(user);
        IssuedToken newRefresh = jwtService.issueRefreshToken(user);
        RefreshToken replacement = createRefreshToken(user, newRefresh, now);
        stored.setRevokedAt(now);
        stored.setReplacedBy(replacement);

        return new TokenPairResponse(
                newAccess.value(),
                newRefresh.value(),
                "Bearer",
                newAccess.expiresAt(),
                newRefresh.expiresAt()
        );
    }

    public void logout(String refreshToken) {
        Claims claims = jwtService.validate(refreshToken, TokenType.REFRESH);
        String tokenHash = tokenHasher.hash(refreshToken);
        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
            if (token.getRevokedAt() == null) {
                token.setRevokedAt(clock.instant());
            }
        });
        jwtService.userId(claims);
    }

    @Transactional(readOnly = true)
    public UserResponse me(java.util.UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return UserResponse.from(user);
    }

    private TokenPairResponse issueTokens(User user) {
        Instant now = clock.instant();
        IssuedToken access = jwtService.issueAccessToken(user);
        IssuedToken refresh = jwtService.issueRefreshToken(user);
        createRefreshToken(user, refresh, now);

        return new TokenPairResponse(
                access.value(),
                refresh.value(),
                "Bearer",
                access.expiresAt(),
                refresh.expiresAt()
        );
    }

    private RefreshToken createRefreshToken(User user, IssuedToken issuedToken, Instant now) {
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setTokenHash(tokenHasher.hash(issuedToken.value()));
        token.setExpiresAt(issuedToken.expiresAt());
        token.setCreatedAt(now);
        return refreshTokenRepository.save(token);
    }

    private void revokeAllForUser(User user, Instant now) {
        refreshTokenRepository.findActiveByUserId(user.getId()).forEach(token -> token.setRevokedAt(now));
    }

    private void ensureActive(User user) {
        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new UserDisabledException();
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
