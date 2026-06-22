const REFRESH_TOKEN_KEY = 'lms_refresh_token';

// Access token lives ONLY in memory - lost on every page reload by design.
// An XSS payload reading arbitrary JS state still only gets a token with a
// <=15 minute blast radius. AuthContext re-hydrates it via silent refresh
// on app boot, using the refresh token below.
let accessToken = null;

export function getAccessToken() {
  return accessToken;
}

export function setAccessToken(token) {
  accessToken = token;
}

// Refresh token: the backend API takes it as a JSON body field rather than
// setting it as an httpOnly cookie, so it has to be readable by JS - it's
// persisted in localStorage as the pragmatic choice here.
//
// KNOWN TRADE-OFF: this is reachable by an XSS payload, unlike the
// memory-only access token above. The production-grade upgrade is moving
// the backend to set this as an httpOnly, Secure, SameSite=Strict cookie on
// /auth/login and /auth/refresh so client JS never touches it at all - that
// was scoped out here to keep the API stateless and easy to exercise
// directly via Swagger/Postman without cookie-jar handling.
export function getRefreshToken() {
  return localStorage.getItem(REFRESH_TOKEN_KEY);
}

export function setRefreshToken(token) {
  localStorage.setItem(REFRESH_TOKEN_KEY, token);
}

export function clearTokens() {
  accessToken = null;
  localStorage.removeItem(REFRESH_TOKEN_KEY);
}
