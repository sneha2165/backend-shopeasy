package com.fashionapp.notification.service;

import com.fashionapp.common.BadRequestException;
import com.fashionapp.notification.entity.OtpPurpose;
import com.fashionapp.notification.entity.OtpToken;
import com.fashionapp.notification.repository.OtpTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class OtpService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int MAX_ATTEMPTS = 5;

    private final OtpTokenRepository otpTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    @Value("${app.otp.expiration-minutes:10}")
    private long otpExpirationMinutes;

    @Transactional
    public boolean generateAndSendOtp(String email, String fullName, OtpPurpose purpose) {
        String normalizedEmail = email.trim().toLowerCase();
        String otp = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));

        otpTokenRepository.deleteByEmailAndPurpose(normalizedEmail, purpose);

        OtpToken token = OtpToken.builder()
                .email(normalizedEmail)
                .otpHash(passwordEncoder.encode(otp))
                .purpose(purpose)
                .expiresAt(Instant.now().plus(otpExpirationMinutes, ChronoUnit.MINUTES))
                .used(false)
                .attempts(0)
                .build();

        otpTokenRepository.save(token);
        emailService.sendOtpEmail(normalizedEmail, fullName, otp, purpose);
        return emailService.isMailConfigured();
    }

    @Transactional(noRollbackFor = BadRequestException.class)
    public void verifyOtp(String email, OtpPurpose purpose, String rawOtp) {
        String normalizedEmail = email.trim().toLowerCase();
        OtpToken otpToken = otpTokenRepository
                .findTopByEmailAndPurposeAndUsedFalseOrderByCreatedAtDesc(normalizedEmail, purpose)
                .orElseThrow(() -> new BadRequestException("No active OTP found. Please request a new OTP."));

        if (Instant.now().isAfter(otpToken.getExpiresAt())) {
            otpToken.setUsed(true);
            otpTokenRepository.save(otpToken);
            throw new BadRequestException("OTP has expired. Please request a new OTP.");
        }

        if (otpToken.getAttempts() >= MAX_ATTEMPTS) {
            otpToken.setUsed(true);
            otpTokenRepository.save(otpToken);
            throw new BadRequestException("Too many invalid OTP attempts. Please request a new OTP.");
        }

        if (!passwordEncoder.matches(rawOtp.trim(), otpToken.getOtpHash())) {
            otpToken.setAttempts(otpToken.getAttempts() + 1);
            otpTokenRepository.save(otpToken);
            throw new BadRequestException("Invalid OTP code. Please check and try again.");
        }

        otpToken.setUsed(true);
        otpTokenRepository.save(otpToken);
    }

    public long getExpirationMinutes() {
        return otpExpirationMinutes;
    }

    public String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        int atIndex = email.indexOf('@');
        String local = email.substring(0, atIndex);
        String domain = email.substring(atIndex);
        if (local.length() <= 2) {
            return local.charAt(0) + "***" + domain;
        }
        return local.substring(0, 2) + "***" + domain;
    }
}
