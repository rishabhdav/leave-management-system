import React from 'react';
import { Routes, Route, Navigate } from 'react-router-dom';
import LoginPage from './pages/LoginPage.jsx';
import EmployeeDashboard from './pages/EmployeeDashboard.jsx';
import ManagerDashboard from './pages/ManagerDashboard.jsx';
import PrivateRoute from './components/PrivateRoute.jsx';
import Navbar from './components/Navbar.jsx';

function DashboardLayout({ children }) {
  return (
    <>
      <Navbar />
      {children}
    </>
  );
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />

      {/* EMPLOYEE-and-above route. Role check happens twice on purpose:
          PrivateRoute is the client-side UX guard (instant redirect, no
          flash of protected content); @PreAuthorize on the backend is the
          real security boundary - a client-side check alone is trivially
          bypassed by calling the API directly. */}
      <Route element={<PrivateRoute allowedRoles={['EMPLOYEE']} />}>
        <Route
          path="/dashboard"
          element={
            <DashboardLayout>
              <EmployeeDashboard />
            </DashboardLayout>
          }
        />
      </Route>

      <Route element={<PrivateRoute allowedRoles={['MANAGER']} />}>
        <Route
          path="/approvals"
          element={
            <DashboardLayout>
              <ManagerDashboard />
            </DashboardLayout>
          }
        />
      </Route>

      <Route path="/" element={<Navigate to="/dashboard" replace />} />
      <Route path="*" element={<Navigate to="/dashboard" replace />} />
    </Routes>
  );
}
