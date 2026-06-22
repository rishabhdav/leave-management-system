import React from 'react';
import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';
import LoadingSpinner from './LoadingSpinner.jsx';

// Loosely mirrors the backend's role hierarchy (ADMIN > MANAGER > EMPLOYEE,
// see SecurityConfig.roleHierarchy()) - a manager passes an
// allowedRoles={['EMPLOYEE']} check too, since they're also an employee
// who applies for their own leave.
const ROLE_RANK = { EMPLOYEE: 0, MANAGER: 1, ADMIN: 2 };

export default function PrivateRoute({ allowedRoles }) {
  const { isAuthenticated, isBooting, user } = useAuth();
  const location = useLocation();

  if (isBooting) {
    return <LoadingSpinner fullPage label="Checking your session..." />;
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  if (allowedRoles?.length) {
    const minRequiredRank = Math.min(...allowedRoles.map((r) => ROLE_RANK[r]));
    const userRank = ROLE_RANK[user.role] ?? -1;
    if (userRank < minRequiredRank) {
      return <Navigate to="/dashboard" replace />;
    }
  }

  return <Outlet />;
}
