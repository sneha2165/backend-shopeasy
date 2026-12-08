package com.fashionapp.auth.service;

import com.fashionapp.auth.dto.OtpLoginVerifyRequest;
import com.fashionapp.auth.dto.ResetPasswordRequest;
import com.fashionapp.auth.entity.Role;
import com.fashionapp.auth.entity.User;
import com.fashionapp.auth.repository.TokenRepository;
import com.fashionapp.auth.repository.UserRepository;
import com.fashionapp.auth.service.impl.AuthServiceImpl;
import com.fashionapp.common.BadRequestException;
import com.fashionapp.notification.entity.OtpPurpose;
import com.fashionapp.notification.entity.OtpToken;
import com.fashionapp.notification.repository.OtpTokenRepository;
import com.fashionapp.notification.service.EmailService;
import com.fashionapp.notification.service.OtpService;
import com.fashionapp.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthOtpAndPasswordResetTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private TokenRepository tokenRepository;

    @Mock
    private OtpTokenRepository otpTokenRepository;

    @Mock
    private EmailService emailService;

    private PasswordEncoder passwordEncoder;
    private OtpService otpService;
    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        otpService = new OtpService(otpTokenRepository, passwordEncoder, emailService);
        ReflectionTestUtils.setField(otpService, "otpExpirationMinutes", 10L);
        JwtUtil jwtUtil = new JwtUtil("TestJwtSecretKeyThatIsAtLeast32CharactersLongForTests!", 86400000L);
        authService = new AuthServiceImpl(userRepository, tokenRepository, passwordEncoder, jwtUtil, otpService);
    }

    @Test
    void verifiesLoginOtpAndIssuesJwtToken() {
        User user = User.builder()
                .id(5L)
                .username("rahul")
                .fullName("Rahul Sharma")
                .email("rahul@example.com")
                .password(passwordEncoder.encode("OldPass@123"))
                .role(Role.CUSTOMER)
                .build();
        OtpToken otpToken = OtpToken.builder()
                .id(1L)
                .email("rahul@example.com")
                .otpHash(passwordEncoder.encode("482910"))
                .purpose(OtpPurpose.LOGIN_OTP)
                .expiresAt(Instant.now().plus(5, ChronoUnit.MINUTES))
                .used(false)
                .attempts(0)
                .build();

        when(userRepository.findByUsernameOrEmail("rahul@example.com", "rahul@example.com")).thenReturn(Optional.of(user));
        when(otpTokenRepository.findTopByEmailAndPurposeAndUsedFalseOrderByCreatedAtDesc("rahul@example.com", OtpPurpose.LOGIN_OTP))
                .thenReturn(Optional.of(otpToken));

        OtpLoginVerifyRequest req = new OtpLoginVerifyRequest();
        req.setIdentifier("rahul@example.com");
        req.setOtp("482910");

        String jwt = authService.verifyLoginOtp(req);

        assertNotNull(jwt);
        assertTrue(otpToken.isUsed());
        verify(tokenRepository).save(any());
    }

    @Test
    void resetsPasswordViaOtpAndRevokesExistingSessions() {
        User user = User.builder()
                .id(5L)
                .username("rahul")
                .fullName("Rahul Sharma")
                .email("rahul@example.com")
                .password(passwordEncoder.encode("OldPass@123"))
                .role(Role.CUSTOMER)
                .build();
        OtpToken otpToken = OtpToken.builder()
                .id(2L)
                .email("rahul@example.com")
                .otpHash(passwordEncoder.encode("654321"))
                .purpose(OtpPurpose.FORGOT_PASSWORD)
                .expiresAt(Instant.now().plus(5, ChronoUnit.MINUTES))
                .used(false)
                .attempts(0)
                .build();

        when(userRepository.findByUsernameOrEmail("rahul", "rahul")).thenReturn(Optional.of(user));
        when(otpTokenRepository.findTopByEmailAndPurposeAndUsedFalseOrderByCreatedAtDesc("rahul@example.com", OtpPurpose.FORGOT_PASSWORD))
                .thenReturn(Optional.of(otpToken));

        ResetPasswordRequest req = new ResetPasswordRequest();
        req.setIdentifier("rahul");
        req.setOtp("654321");
        req.setNewPassword("NewSecure@2026");

        authService.resetPasswordWithOtp(req);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertTrue(passwordEncoder.matches("NewSecure@2026", userCaptor.getValue().getPassword()));
        verify(tokenRepository).deleteByUser(user);
        assertTrue(otpToken.isUsed());
    }

    @Test
    void rejectsExpiredOtp() {
        OtpToken expired = OtpToken.builder()
                .id(3L)
                .email("rahul@example.com")
                .otpHash(passwordEncoder.encode("123456"))
                .purpose(OtpPurpose.LOGIN_OTP)
                .expiresAt(Instant.now().minus(1, ChronoUnit.MINUTES))
                .used(false)
                .attempts(0)
                .build();

        when(otpTokenRepository.findTopByEmailAndPurposeAndUsedFalseOrderByCreatedAtDesc("rahul@example.com", OtpPurpose.LOGIN_OTP))
                .thenReturn(Optional.of(expired));

        assertThrows(BadRequestException.class, () -> otpService.verifyOtp("rahul@example.com", OtpPurpose.LOGIN_OTP, "123456"));
        assertTrue(expired.isUsed());
    }
}
