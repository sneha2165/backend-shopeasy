package com.fashionapp.auth.service.impl;

import com.fashionapp.address.service.AddressService;
import com.fashionapp.auth.dto.LoginRequest;
import com.fashionapp.auth.dto.OtpDispatchResponse;
import com.fashionapp.auth.dto.OtpLoginVerifyRequest;
import com.fashionapp.auth.dto.RegisterRequest;
import com.fashionapp.auth.dto.ResetPasswordRequest;
import com.fashionapp.auth.dto.UpdateProfileRequest;
import com.fashionapp.auth.dto.UserResponse;
import com.fashionapp.auth.entity.Role;
import com.fashionapp.auth.entity.Token;
import com.fashionapp.auth.entity.User;
import com.fashionapp.auth.repository.TokenRepository;
import com.fashionapp.auth.repository.UserRepository;
import com.fashionapp.auth.service.AuthService;
import com.fashionapp.common.AppException;
import com.fashionapp.common.BadRequestException;
import com.fashionapp.common.ResourceNotFoundException;
import com.fashionapp.notification.entity.OtpPurpose;
import com.fashionapp.notification.service.OtpService;
import com.fashionapp.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final TokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final OtpService otpService;

    @Override
    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new AppException("Username already taken", HttpStatus.CONFLICT);
        }

        if (userRepository.existsByEmail(request.getEmail())) {
            throw new AppException("Email already registered", HttpStatus.CONFLICT);
        }

        String normalizedPhone = request.getPhone() != null && !request.getPhone().trim().isEmpty()
                ? AddressService.normalizeIndianPhone(request.getPhone())
                : null;

        User user = User.builder()
                .username(request.getUsername().trim().toLowerCase())
                .fullName(request.getFullName().trim())
                .email(request.getEmail().trim().toLowerCase())
                .phone(normalizedPhone)
                .password(passwordEncoder.encode(request.getPassword()))
                .role(Role.CUSTOMER)
                .build();

        User savedUser = userRepository.save(user);
        log.info("Registered new customer user: {}", savedUser.getUsername());

        return mapToUserResponse(savedUser);
    }

    @Override
    @Transactional
    public String login(LoginRequest request) {
        String identifier = request.getIdentifier().trim().toLowerCase();

        User user = userRepository.findByUsernameOrEmail(identifier, identifier)
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        return issueSessionToken(user);
    }

    @Override
    @Transactional
    public OtpDispatchResponse sendLoginOtp(String identifier) {
        User user = findUserByIdentifier(identifier)
                .orElseThrow(() -> new BadRequestException("No account found for that email or username."));

        boolean mailConfigured = otpService.generateAndSendOtp(
                user.getEmail(),
                user.getFullName(),
                OtpPurpose.LOGIN_OTP
        );
        return OtpDispatchResponse.builder()
                .maskedEmail(otpService.maskEmail(user.getEmail()))
                .expiresInMinutes(otpService.getExpirationMinutes())
                .mailConfigured(mailConfigured)
                .build();
    }

    @Override
    @Transactional(noRollbackFor = BadRequestException.class)
    public String verifyLoginOtp(OtpLoginVerifyRequest request) {
        User user = findUserByIdentifier(request.getIdentifier())
                .orElseThrow(() -> new BadRequestException("Invalid email/username or OTP."));

        otpService.verifyOtp(user.getEmail(), OtpPurpose.LOGIN_OTP, request.getOtp());
        return issueSessionToken(user);
    }

    @Override
    @Transactional
    public OtpDispatchResponse sendPasswordResetOtp(String identifier) {
        User user = findUserByIdentifier(identifier)
                .orElseThrow(() -> new BadRequestException("No account found for that email or username."));

        boolean mailConfigured = otpService.generateAndSendOtp(
                user.getEmail(),
                user.getFullName(),
                OtpPurpose.FORGOT_PASSWORD
        );
        return OtpDispatchResponse.builder()
                .maskedEmail(otpService.maskEmail(user.getEmail()))
                .expiresInMinutes(otpService.getExpirationMinutes())
                .mailConfigured(mailConfigured)
                .build();
    }

    @Override
    @Transactional(noRollbackFor = BadRequestException.class)
    public void resetPasswordWithOtp(ResetPasswordRequest request) {
        User user = findUserByIdentifier(request.getIdentifier())
                .orElseThrow(() -> new BadRequestException("No account found for that email or username."));

        otpService.verifyOtp(user.getEmail(), OtpPurpose.FORGOT_PASSWORD, request.getOtp());

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        tokenRepository.deleteByUser(user);
        log.info("Password reset completed via OTP for user: {}", user.getUsername());
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User", "username", username));

        return mapToUserResponse(user);
    }

    @Override
    @Transactional
    public UserResponse updateProfile(String username, UpdateProfileRequest request) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User", "username", username));

        user.setFullName(request.getFullName().trim());
        String normalizedPhone = request.getPhone() != null && !request.getPhone().trim().isEmpty()
                ? AddressService.normalizeIndianPhone(request.getPhone())
                : null;
        user.setPhone(normalizedPhone);
        return mapToUserResponse(userRepository.save(user));
    }

    @Override
    @Transactional
    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            tokenRepository.deleteByToken(token);
            log.info("Token revoked successfully upon logout");
        }
    }

    private java.util.Optional<User> findUserByIdentifier(String identifier) {
        String normalized = identifier.trim().toLowerCase();
        return userRepository.findByUsernameOrEmail(normalized, normalized);
    }

    private String issueSessionToken(User user) {
        String jwt = jwtUtil.generateToken(user.getUsername(), user.getRole().name(), user.getId());
        Date expiryDate = jwtUtil.getExpirationDateFromToken(jwt);

        Token tokenEntity = Token.builder()
                .token(jwt)
                .user(user)
                .expiresAt(expiryDate.toInstant())
                .build();

        tokenRepository.save(tokenEntity);
        log.info("User authenticated successfully: {} (Role: {})", user.getUsername(), user.getRole());
        return jwt;
    }

    private UserResponse mapToUserResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .role(user.getRole().name())
                .createdAt(user.getCreatedAt())
                .build();
    }
}
