import axios from 'axios';
import { getAccessToken, getRefreshToken, clearTokens } from './tokenStore';

const baseURL = import.meta.env.VITE_API_BASE_URL || '/api';

const axiosInstance = axios.create({ baseURL });

// Injected once by AuthContext on mount. Keeping this as a plain callback
// pair (rather than importing AuthContext/React here) means the axios layer
// has no dependency on React at all - it's pure HTTP plumbing, easy to unit
// test or swap frameworks around later.
let refreshFn = null;
let onRefreshFailure = null;

export function setAuthHandlers({ refreshFn: refresh, onRefreshFailure: onFailure }) {
  refreshFn = refresh;
  onRefreshFailure = onFailure;
}

// While a refresh is in flight, every other 401'd request queues here
// instead of firing its own concurrent /auth/refresh call - five tabs/
// requests hitting 401 at once should trigger ONE refresh, not five
// (which would race each other against the backend's refresh-token
// rotation and fail four of them).
let isRefreshing = false;
let pendingQueue = [];

function flushQueue(error, newAccessToken) {
  pendingQueue.forEach(({ resolve, reject }) => {
    if (error) reject(error);
    else resolve(newAccessToken);
  });
  pendingQueue = [];
}

axiosInstance.interceptors.request.use((config) => {
  const isAuthEndpoint = config.url?.startsWith('/auth/');
  const token = getAccessToken();
  if (token && !isAuthEndpoint) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

axiosInstance.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config;
    const status = error.response?.status;
    const isAuthEndpoint = originalRequest?.url?.startsWith('/auth/');

    // Only ever retry once per request (the _retry flag), never touch
    // /auth/* responses (a 401 from /auth/login is just "wrong password",
    // not an expired-token situation), and bail immediately if there's no
    // refresh token to even attempt a refresh with.
    if (status !== 401 || isAuthEndpoint || originalRequest._retry) {
      return Promise.reject(error);
    }
    if (!getRefreshToken()) {
      onRefreshFailure?.();
      return Promise.reject(error);
    }

    if (isRefreshing) {
      return new Promise((resolve, reject) => {
        pendingQueue.push({ resolve, reject });
      }).then((newAccessToken) => {
        originalRequest.headers.Authorization = `Bearer ${newAccessToken}`;
        return axiosInstance(originalRequest);
      });
    }

    originalRequest._retry = true;
    isRefreshing = true;

    try {
      const newAccessToken = await refreshFn();
      flushQueue(null, newAccessToken);
      originalRequest.headers.Authorization = `Bearer ${newAccessToken}`;
      return axiosInstance(originalRequest);
    } catch (refreshError) {
      flushQueue(refreshError, null);
      clearTokens();
      onRefreshFailure?.();
      return Promise.reject(refreshError);
    } finally {
      isRefreshing = false;
    }
  }
);

export default axiosInstance;
