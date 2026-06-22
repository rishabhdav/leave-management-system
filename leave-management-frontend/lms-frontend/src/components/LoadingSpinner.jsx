import React from 'react';
import './LoadingSpinner.css';

export default function LoadingSpinner({ label = 'Loading...', fullPage = false }) {
  return (
    <div className={fullPage ? 'spinner-fullpage' : 'spinner-inline'}>
      <span className="spinner" aria-hidden="true" />
      <span className="spinner-label">{label}</span>
    </div>
  );
}
