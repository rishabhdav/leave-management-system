# Leave Management — Frontend

React 18 (hooks, no class components) + Vite + react-router-dom v6 + axios.

## Setup

```bash
npm install
cp .env.example .env       # defaults are fine for local dev
npm run dev                # http://localhost:3000
```

Requires the backend running on `http://localhost:8080` (the dev server
proxies `/api/*` to it — see `vite.config.js`).

```bash
npm run build               # production build -> dist/
npm run preview             # serve the production build locally
npm run lint                # eslint
```

## Folder structure

```
src/
  api/
    axiosInstance.js   axios instance + request/response interceptors
                        (attach token, auto-refresh-on-401, retry once)
    tokenStore.js       in-memory access token + localStorage refresh token
  context/
    AuthContext.jsx     auth state, login/logout, silent refresh on boot
  hooks/
    useAuth.js
  components/           shared, reusable UI (PrivateRoute, Navbar, Modal,
                         StatusBadge, LoadingSpinner, ErrorBanner, Pagination,
                         LeaveBalanceRing)
  pages/                LoginPage, EmployeeDashboard, ManagerDashboard
  services/             thin wrappers around axiosInstance, one per
                         backend resource (authService, leaveService)
```

## Key decisions

- **Access token in memory only, refresh token in localStorage.** The access
  token never touches `localStorage`/`sessionStorage`, so an XSS payload
  reading arbitrary JS state can't read it directly — only the in-flight
  variable, with a ≤15 min blast radius. The refresh token has to be
  JS-readable because the backend API takes it as a JSON body field rather
  than setting an httpOnly cookie. See the comment in `tokenStore.js` for the
  trade-off and the production upgrade path (httpOnly + Secure +
  SameSite=Strict cookie on the backend).
- **Silent refresh on app boot.** Because the access token is memory-only,
  reloading the page loses it. `AuthContext` attempts one refresh on mount
  before rendering any protected route, so a logged-in user isn't bounced to
  `/login` on every F5.
- **Axios interceptor queues concurrent 401s.** If five requests 401 at the
  same moment, only one `/auth/refresh` call fires; the other four wait on
  that same in-flight promise and retry once it resolves. Without this,
  concurrent refresh calls would race the backend's refresh-token rotation
  and most of them would fail.
- **Client-side validation mirrors backend Bean Validation** (`@FutureOrPresent`,
  `@NotBlank`, `@Size`) so common mistakes never round-trip to the server —
  but the server-side check is still the real source of truth.
