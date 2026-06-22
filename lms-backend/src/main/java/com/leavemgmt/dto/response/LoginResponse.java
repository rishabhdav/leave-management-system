package com.leavemgmt.dto.response;

import com.leavemgmt.entity.enums.Role;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class LoginResponse {
    private String accessToken;
    private String refreshToken;
    private String tokenType;
    private long expiresIn;
    private String name;
    private String email;
    private Role role;
}
