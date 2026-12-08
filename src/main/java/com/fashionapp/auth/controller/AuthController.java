package com.fashionapp.auth.controller;

import com.fashionapp.auth.dto.AuthResponseData;
import com.fashionapp.auth.dto.LoginRequest;
import com.fashionapp.auth.dto.OtpDispatchResponse;
import com.fashionapp.auth.dto.OtpLoginVerifyRequest;
import com.fashionapp.auth.dto.OtpSendRequest;
import com.fashionapp.auth.dto.RegisterRequest;
import com.fashionapp.auth.dto.ResetPasswordRequest;
import com.fashionapp.auth.dto.UpdateProfileRequest;
import com.fashionapp.auth.dto.UserResponse;
import com.fashionapp.auth.service.AuthService;
import com.fashionapp.common.ApiResponse;
import com.fashionapp.common.AppConstants;
import com.fashionapp.security.JwtUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Endpoints for registration, login, email OTP, forgot password, and logout")
public class AuthController {

    private final AuthService authService;
    private final JwtUtil jwtUtil;

    @Value("${app.cookie.secure:false}")
    private boolean cookieSecure;

    @Value("${app.cookie.same-site:Strict}")
    private String cookieSameSite;

    @Value("${app.jwt.expiration-ms:86400000}")
    private long expirationMs;

    @PostMapping("/signup")
    @Operation(summary = "Register a new customer account")
    public ResponseEntity<ApiResponse<UserResponse>> signup(@Valid @RequestBody RegisterRequest request) {
        UserResponse response = authService.register(request);
        return new ResponseEntity<>(
                ApiResponse.success(HttpStatus.CREATED.value(), "Account created successfully", response),
                HttpStatus.CREATED
        );
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate user with password and issue HttpOnly authToken cookie")
    public ResponseEntity<ApiResponse<AuthResponseData>> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletResponse response) {
        String token = authService.login(request);
        return buildAuthenticatedResponse(token, response, "Login successful");
    }

    @PostMapping("/login-otp/send")
    @Operation(summary = "Send a 6-digit login OTP to the user's registered email")
    public ResponseEntity<ApiResponse<OtpDispatchResponse>> sendLoginOtp(@Valid @RequestBody OtpSendRequest request) {
        OtpDispatchResponse data = authService.sendLoginOtp(request.getIdentifier());
        String msg = data.isMailConfigured()
                ? "Login OTP sent to " + data.getMaskedEmail()
                : "OTP generated for " + data.getMaskedEmail() + " (SMTP not configured; see backend console logs)";
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK.value(), msg, data));
    }

    @PostMapping("/login-otp/verify")
    @Operation(summary = "Verify email OTP and issue HttpOnly authToken cookie")
    public ResponseEntity<ApiResponse<AuthResponseData>> verifyLoginOtp(
            @Valid @RequestBody OtpLoginVerifyRequest request,
            HttpServletResponse response) {
        String token = authService.verifyLoginOtp(request);
        return buildAuthenticatedResponse(token, response, "OTP login successful");
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Send a 6-digit password reset OTP to the user's registered email")
    public ResponseEntity<ApiResponse<OtpDispatchResponse>> forgotPassword(@Valid @RequestBody OtpSendRequest request) {
        OtpDispatchResponse data = authService.sendPasswordResetOtp(request.getIdentifier());
        String msg = data.isMailConfigured()
                ? "Password reset OTP sent to " + data.getMaskedEmail()
                : "Reset OTP generated for " + data.getMaskedEmail() + " (SMTP not configured; see backend console logs)";
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK.value(), msg, data));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Verify reset OTP and update user password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPasswordWithOtp(request);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK.value(), "Password reset successfully. Please sign in.", null));
    }

    @GetMapping("/me")
    @Operation(summary = "Fetch current authenticated user session")
    public ResponseEntity<ApiResponse<UserResponse>> getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(HttpStatus.UNAUTHORIZED.value(), "Unauthorized"));
        }

        UserResponse userResponse = authService.getCurrentUser(authentication.getName());
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK.value(), "User session retrieved successfully", userResponse));
    }

    @PutMapping("/profile")
    @Operation(summary = "Update current authenticated user's profile details")
    public ResponseEntity<ApiResponse<UserResponse>> updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(HttpStatus.UNAUTHORIZED.value(), "Unauthorized"));
        }

        UserResponse updated = authService.updateProfile(authentication.getName(), request);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK.value(), "Profile updated successfully", updated));
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke token and clear authToken cookie")
    public ResponseEntity<ApiResponse<Void>> logout(HttpServletRequest request, HttpServletResponse response) {
        String token = extractToken(request);
        if (token != null) {
            authService.logout(token);
        }

        addAuthCookie(response, "", 0);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK.value(), "Logged out successfully", null));
    }

    private ResponseEntity<ApiResponse<AuthResponseData>> buildAuthenticatedResponse(
            String token,
            HttpServletResponse response,
            String message) {
        String username = jwtUtil.getUsernameFromToken(token);
        UserResponse userResponse = authService.getCurrentUser(username);
        addAuthCookie(response, token, expirationMs / 1000);

        AuthResponseData responseData = AuthResponseData.builder()
                .user(userResponse)
                .build();
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK.value(), message, responseData));
    }

    private void addAuthCookie(HttpServletResponse response, String value, long maxAgeSeconds) {
        ResponseCookie cookie = ResponseCookie.from(AppConstants.AUTH_COOKIE_NAME, value)
                .httpOnly(true)
                .secure(cookieSecure)
                .path("/")
                .maxAge(maxAgeSeconds)
                .sameSite(cookieSameSite)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private String extractToken(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return null;
        }
        for (Cookie cookie : request.getCookies()) {
            if (AppConstants.AUTH_COOKIE_NAME.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
