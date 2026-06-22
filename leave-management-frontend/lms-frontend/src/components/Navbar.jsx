import React from 'react';
import { NavLink } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';
import './Navbar.css';

const ROLE_RANK = { EMPLOYEE: 0, MANAGER: 1, ADMIN: 2 };

export default function Navbar() {
  const { user, logout } = useAuth();
  const canApprove = user && ROLE_RANK[user.role] >= ROLE_RANK.MANAGER;

  return (
    <header className="navbar">
      <div className="navbar-inner">
        <div className="navbar-brand">
          <span className="navbar-mark" aria-hidden="true" />
          <span>Leave</span>
        </div>

        <nav className="navbar-links">
          <NavLink to="/dashboard" className={({ isActive }) => (isActive ? 'navlink active' : 'navlink')}>
            My Leaves
          </NavLink>
          {canApprove && (
            <NavLink to="/approvals" className={({ isActive }) => (isActive ? 'navlink active' : 'navlink')}>
              Approvals
            </NavLink>
          )}
        </nav>

        <div className="navbar-user">
          <span className="navbar-user-name">{user?.name}</span>
          <span className="navbar-user-role">{user?.role}</span>
          <button type="button" className="btn btn-ghost btn-sm" onClick={logout}>
            Log out
          </button>
        </div>
      </div>
    </header>
  );
}
