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
import com.ticketrush.rbac.Role;
import com.ticketrush.rbac.RoleName;
import com.ticketrush.rbac.RoleRepository;
import com.ticketrush.users.User;
import com.ticketrush.users.UserRepository;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private TokenHasher tokenHasher;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        authService = new AuthService(
                userRepository,
                roleRepository,
                refreshTokenRepository,
                passwordEncoder,
                jwtService,
                tokenHasher,
                clock
        );
    }

    @Test
    void registerAssignsCustomerRoleAndHashesPassword() {
        when(userRepository.existsByEmail("customer@example.com")).thenReturn(false);
        when(roleRepository.findByName(RoleName.CUSTOMER.name()))
                .thenReturn(Optional.of(new Role(RoleName.CUSTOMER.name())));
        when(passwordEncoder.encode("password123")).thenReturn("hashed-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(UUID.randomUUID());
            return user;
        });

        UserResponse response = authService.register(
                new RegisterRequest("Customer@Example.com", "password123", "Test Customer")
        );

        assertEquals("customer@example.com", response.email());
        assertEquals(List.of("CUSTOMER"), response.roles());
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertEquals("hashed-password", userCaptor.getValue().getPasswordHash());
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmail("customer@example.com")).thenReturn(true);

        assertThrows(
                EmailAlreadyExistsException.class,
                () -> authService.register(new RegisterRequest("customer@example.com", "password123", "Test"))
        );
        verify(userRepository, never()).save(any());
    }

    @Test
    void loginReturnsTokenPairAndStoresRefreshHash() {
        User user = testUser();
        when(userRepository.findByEmail("customer@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hashed-password")).thenReturn(true);
        when(jwtService.issueAccessToken(user))
                .thenReturn(new IssuedToken("access-token", "aid", NOW.plus(Duration.ofMinutes(15))));
        when(jwtService.issueRefreshToken(user))
                .thenReturn(new IssuedToken("refresh-token", "rid", NOW.plus(Duration.ofDays(7))));
        when(tokenHasher.hash("refresh-token")).thenReturn("refresh-hash");
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TokenPairResponse response = authService.login(new LoginRequest("customer@example.com", "password123"));

        assertEquals("access-token", response.accessToken());
        assertEquals("refresh-token", response.refreshToken());
        ArgumentCaptor<RefreshToken> tokenCaptor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(tokenCaptor.capture());
        assertEquals("refresh-hash", tokenCaptor.getValue().getTokenHash());
    }

    @Test
    void loginRejectsWrongPassword() {
        User user = testUser();
        when(userRepository.findByEmail("customer@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "hashed-password")).thenReturn(false);

        assertThrows(
                InvalidCredentialsException.class,
                () -> authService.login(new LoginRequest("customer@example.com", "wrong-password"))
        );
        verify(jwtService, never()).issueAccessToken(any());
    }

    @Test
    void refreshRotatesTokenAndLinksReplacement() {
        User user = testUser();
        RefreshToken stored = storedRefreshToken(user, null);
        Claims claims = org.mockito.Mockito.mock(Claims.class);

        when(jwtService.validate("refresh-token", TokenType.REFRESH)).thenReturn(claims);
        when(tokenHasher.hash("refresh-token")).thenReturn("old-hash");
        when(refreshTokenRepository.findByTokenHash("old-hash")).thenReturn(Optional.of(stored));
        when(jwtService.userId(claims)).thenReturn(user.getId());
        when(jwtService.issueAccessToken(user))
                .thenReturn(new IssuedToken("new-access", "aid", NOW.plus(Duration.ofMinutes(15))));
        when(jwtService.issueRefreshToken(user))
                .thenReturn(new IssuedToken("new-refresh", "rid", NOW.plus(Duration.ofDays(7))));
        when(tokenHasher.hash("new-refresh")).thenReturn("new-hash");
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TokenPairResponse response = authService.refresh(new RefreshRequest("refresh-token"));

        assertEquals("new-access", response.accessToken());
        assertEquals("new-refresh", response.refreshToken());
        assertEquals(NOW, stored.getRevokedAt());
        assertNotNull(stored.getReplacedBy());
        assertEquals("new-hash", stored.getReplacedBy().getTokenHash());
    }

    @Test
    void refreshReplayRevokesAllActiveTokensForUser() {
        User user = testUser();
        RefreshToken replayed = storedRefreshToken(user, NOW.minusSeconds(60));
        RefreshToken active = storedRefreshToken(user, null);
        Claims claims = org.mockito.Mockito.mock(Claims.class);

        when(jwtService.validate("refresh-token", TokenType.REFRESH)).thenReturn(claims);
        when(tokenHasher.hash("refresh-token")).thenReturn("old-hash");
        when(refreshTokenRepository.findByTokenHash("old-hash")).thenReturn(Optional.of(replayed));
        when(refreshTokenRepository.findActiveByUserId(user.getId())).thenReturn(List.of(active));

        assertThrows(
                InvalidTokenException.class,
                () -> authService.refresh(new RefreshRequest("refresh-token"))
        );
        assertEquals(NOW, active.getRevokedAt());
        verify(jwtService, never()).issueRefreshToken(any());
    }

    private User testUser() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("customer@example.com");
        user.setPasswordHash("hashed-password");
        user.setFullName("Test Customer");
        user.setStatus("ACTIVE");
        user.setRoles(new java.util.HashSet<>(Set.of(new Role(RoleName.CUSTOMER.name()))));
        return user;
    }

    private RefreshToken storedRefreshToken(User user, Instant revokedAt) {
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setTokenHash("old-hash");
        token.setExpiresAt(NOW.plus(Duration.ofDays(7)));
        token.setRevokedAt(revokedAt);
        return token;
    }
}
