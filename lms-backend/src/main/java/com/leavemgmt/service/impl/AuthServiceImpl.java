package com.leavemgmt.service.impl;

import com.leavemgmt.dto.request.LoginRequest;
import com.leavemgmt.dto.request.RefreshTokenRequest;
import com.leavemgmt.dto.response.LoginResponse;
import com.leavemgmt.entity.RefreshToken;
import com.leavemgmt.entity.User;
import com.leavemgmt.exception.UnauthorizedActionException;
import com.leavemgmt.repository.RefreshTokenRepository;
import com.leavemgmt.repository.UserRepository;
import com.leavemgmt.security.JwtUtil;
import com.leavemgmt.security.SecurityUser;
import com.leavemgmt.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * DECISION: access token (stateless JWT, 15 min) + refresh token (opaque,
 * DB-backed, 7 days, rotated on every use). A single long-lived JWT would be
 * simpler, but it can't be revoked before it expires - stolen token, fired
 * employee, anything - it just keeps working. Splitting the two means the
 * blast radius of a stolen access token is at most 15 minutes, and the
 * refresh token (the thing actually worth stealing) can be revoked
 * immediately by deleting/flagging its DB row.
 *
 * DECISION: refresh rotation. Each successful /auth/refresh call revokes the
 * token it was given and issues a brand new one. This means a refresh token
 * is single-use; if an attacker ever replays a stolen-but-already-used
 * token, you get an immediate signal (the row is already revoked) instead of
 * silent, undetectable reuse.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {

    private final AuthenticationManager authenticationManager;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtUtil jwtUtil;

    @Value("${app.jwt.refresh-token-expiry-ms}")
    private long refreshTokenExpiryMs;

    @Override
    public LoginResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword()));

        SecurityUser principal = (SecurityUser) authentication.getPrincipal();
        User user = principal.getUser();

        String accessToken = jwtUtil.generateAccessToken(principal);
        String refreshToken = issueRefreshToken(user);

        log.info("User {} logged in successfully", user.getEmail());
        return buildLoginResponse(user, accessToken, refreshToken);
    }

    @Override
    @Transactional
    public LoginResponse refresh(RefreshTokenRequest request) {
        String tokenHash = jwtUtil.hashToken(request.getRefreshToken());
        RefreshToken stored = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new UnauthorizedActionException("Invalid refresh token"));

        if (stored.isRevoked() || stored.getExpiryDate().isBefore(Instant.now())) {
            throw new UnauthorizedActionException("Refresh token expired or revoked, please log in again");
        }

        stored.setRevoked(true);
        refreshTokenRepository.save(stored);

        User user = stored.getUser();
        SecurityUser principal = new SecurityUser(user);
        String newAccessToken = jwtUtil.generateAccessToken(principal);
        String newRefreshToken = issueRefreshToken(user);

        log.info("Access token refreshed for user {}", user.getEmail());
        return buildLoginResponse(user, newAccessToken, newRefreshToken);
    }

    @Override
    @Transactional
    public void logout(RefreshTokenRequest request) {
        String tokenHash = jwtUtil.hashToken(request.getRefreshToken());
        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(rt -> {
            rt.setRevoked(true);
            refreshTokenRepository.save(rt);
        });
    }

    private String issueRefreshToken(User user) {
        String rawToken = jwtUtil.generateOpaqueToken();
        RefreshToken entity = RefreshToken.builder()
                .tokenHash(jwtUtil.hashToken(rawToken))
                .user(user)
                .expiryDate(Instant.now().plusMillis(refreshTokenExpiryMs))
                .revoked(false)
                .build();
        refreshTokenRepository.save(entity);
        return rawToken; // raw value goes to the client, only the hash is ever persisted
    }

    private LoginResponse buildLoginResponse(User user, String accessToken, String refreshToken) {
        return LoginResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(jwtUtil.getAccessTokenExpiryMs() / 1000)
                .name(user.getName())
                .email(user.getEmail())
                .role(user.getRole())
                .build();
    }
}
