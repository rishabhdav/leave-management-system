import React from 'react';
import './StatusBadge.css';

const STATUS_CONFIG = {
  PENDING: { label: 'Pending', className: 'badge-pending' },
  APPROVED: { label: 'Approved', className: 'badge-approved' },
  REJECTED: { label: 'Rejected', className: 'badge-rejected' },
  CANCELLED: { label: 'Cancelled', className: 'badge-cancelled' },
};

export default function StatusBadge({ status }) {
  const config = STATUS_CONFIG[status] ?? { label: status, className: 'badge-cancelled' };
  return <span className={`status-badge ${config.className}`}>{config.label}</span>;
}
