import React from 'react';
import './LeaveBalanceRing.css';

const TYPE_LABELS = { CASUAL: 'Casual', SICK: 'Sick', EARNED: 'Earned', UNPAID: 'Unpaid' };
const RADIUS = 30;
const CIRCUMFERENCE = 2 * Math.PI * RADIUS;

// Signature visual element of the dashboard - leave balance as a radial
// ring rather than a plain number, because "how much time off is left" is
// the actual job of this screen.
export default function LeaveBalanceRing({ leaveType, totalDays, usedDays, remainingDays }) {
  const usedRatio = totalDays > 0 ? Math.min(usedDays / totalDays, 1) : 0;
  const dashOffset = CIRCUMFERENCE * (1 - usedRatio);

  return (
    <div className="balance-ring">
      <svg viewBox="0 0 72 72" width="72" height="72">
        <circle cx="36" cy="36" r={RADIUS} className="ring-track" />
        <circle
          cx="36"
          cy="36"
          r={RADIUS}
          className="ring-fill"
          strokeDasharray={CIRCUMFERENCE}
          strokeDashoffset={dashOffset}
        />
        <text x="36" y="33" className="ring-number" textAnchor="middle">
          {remainingDays}
        </text>
        <text x="36" y="46" className="ring-unit" textAnchor="middle">
          left
        </text>
      </svg>
      <span className="balance-ring-label">{TYPE_LABELS[leaveType] ?? leaveType}</span>
      <span className="balance-ring-sub">
        {usedDays} / {totalDays} used
      </span>
    </div>
  );
}
