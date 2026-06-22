package com.leavemgmt.service;

import com.leavemgmt.dto.request.LoginRequest;
import com.leavemgmt.dto.request.RefreshTokenRequest;
import com.leavemgmt.dto.response.LoginResponse;

public interface AuthService {
    LoginResponse login(LoginRequest request);
    LoginResponse refresh(RefreshTokenRequest request);
    void logout(RefreshTokenRequest request);
}
