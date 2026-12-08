package com.fashionapp.auth.service;

import com.fashionapp.auth.dto.LoginRequest;
import com.fashionapp.auth.dto.OtpDispatchResponse;
import com.fashionapp.auth.dto.OtpLoginVerifyRequest;
import com.fashionapp.auth.dto.RegisterRequest;
import com.fashionapp.auth.dto.ResetPasswordRequest;
import com.fashionapp.auth.dto.UpdateProfileRequest;
import com.fashionapp.auth.dto.UserResponse;

public interface AuthService {

    UserResponse register(RegisterRequest request);

    String login(LoginRequest request);

    OtpDispatchResponse sendLoginOtp(String identifier);

    String verifyLoginOtp(OtpLoginVerifyRequest request);

    OtpDispatchResponse sendPasswordResetOtp(String identifier);

    void resetPasswordWithOtp(ResetPasswordRequest request);

    UserResponse getCurrentUser(String username);

    UserResponse updateProfile(String username, UpdateProfileRequest request);

    void logout(String token);
}
