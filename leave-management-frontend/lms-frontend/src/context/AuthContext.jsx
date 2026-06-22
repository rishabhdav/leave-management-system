import React, { createContext, useState, useEffect, useCallback } from 'react';
import { login as loginApi, refreshTokens as refreshApi, logout as logoutApi } from '../services/authService';
import { getRefreshToken, setAccessToken, setRefreshToken, clearTokens } from '../api/tokenStore';
import { setAuthHandlers } from '../api/axiosInstance';

export const AuthContext = createContext(null);

/**
 * Single source of truth for "who's logged in". Two things worth calling
 * out for an interview:
 *
 * 1. performRefresh() is shared between the axios interceptor's auto-retry
 *    path AND the one-time silent-refresh-on-boot effect below, instead of
 *    being implemented twice. Same logic, two call sites.
 * 2. isBooting exists because the access token is memory-only (see
 *    tokenStore.js) and is therefore gone after every page reload.
 *    PrivateRoute shows a spinner during this window rather than bouncing
 *    a genuinely logged-in user to /login for a split second on every F5.
 */
export function AuthProvider({ children }) {
  const [user, setUser] = useState(null); // { name, email, role } | null
  const [isBooting, setIsBooting] = useState(true);

  const performRefresh = useCallback(async () => {
    const storedRefreshToken = getRefreshToken();
    if (!storedRefreshToken) {
      throw new Error('No refresh token available');
    }
    const data = await refreshApi(storedRefreshToken);
    setAccessToken(data.accessToken);
    setRefreshToken(data.refreshToken); // rotated - old one is now revoked server-side
    setUser({ name: data.name, email: data.email, role: data.role });
    return data.accessToken;
  }, []);

  const handleAuthFailure = useCallback(() => {
    clearTokens();
    setUser(null);
  }, []);

  // Registered once, before the silent-refresh effect below runs, so the
  // axios layer always has a handler ready - see axiosInstance.js for why
  // it's a plain callback pair rather than a Context import.
  useEffect(() => {
    setAuthHandlers({ refreshFn: performRefresh, onRefreshFailure: handleAuthFailure });
  }, [performRefresh, handleAuthFailure]);

  useEffect(() => {
    performRefresh()
      .catch(() => clearTokens())
      .finally(() => setIsBooting(false));
  }, [performRefresh]);

  const login = useCallback(async (email, password) => {
    const data = await loginApi(email, password);
    setAccessToken(data.accessToken);
    setRefreshToken(data.refreshToken);
    setUser({ name: data.name, email: data.email, role: data.role });
    return data;
  }, []);

  const logout = useCallback(async () => {
    const storedRefreshToken = getRefreshToken();
    clearTokens();
    setUser(null);
    if (storedRefreshToken) {
      // Best-effort server-side revocation. The client has already logged
      // itself out either way, so a network failure here shouldn't block it
      // or surface an error to the user.
      logoutApi(storedRefreshToken).catch(() => {});
    }
  }, []);

  const value = {
    user,
    isAuthenticated: Boolean(user),
    isBooting,
    login,
    logout,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
