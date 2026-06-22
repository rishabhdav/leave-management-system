import React, { useState, useEffect, useCallback } from 'react';
import { applyLeave, getMyLeaves, getLeaveBalance } from '../services/leaveService';
import LeaveBalanceRing from '../components/LeaveBalanceRing.jsx';
import StatusBadge from '../components/StatusBadge.jsx';
import LoadingSpinner from '../components/LoadingSpinner.jsx';
import ErrorBanner from '../components/ErrorBanner.jsx';
import Pagination from '../components/Pagination.jsx';
import './EmployeeDashboard.css';

const LEAVE_TYPES = ['CASUAL', 'SICK', 'EARNED', 'UNPAID'];
const STATUS_FILTERS = ['ALL', 'PENDING', 'APPROVED', 'REJECTED', 'CANCELLED'];
const PAGE_SIZE = 5;

function todayISO() {
  return new Date().toISOString().slice(0, 10);
}

function titleCase(s) {
  return s.charAt(0) + s.slice(1).toLowerCase();
}

const initialFormState = { leaveType: 'CASUAL', startDate: '', endDate: '', reason: '' };

export default function EmployeeDashboard() {
  const [balance, setBalance] = useState({ data: [], isLoading: true, error: '' });
  const [history, setHistory] = useState({ data: null, isLoading: true, error: '' });
  const [page, setPage] = useState(0);
  const [statusFilter, setStatusFilter] = useState('ALL');

  const [form, setForm] = useState(initialFormState);
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitError, setSubmitError] = useState('');
  const [submitSuccess, setSubmitSuccess] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  const loadBalance = useCallback(async () => {
    setBalance((prev) => ({ ...prev, isLoading: true, error: '' }));
    try {
      const data = await getLeaveBalance();
      setBalance({ data, isLoading: false, error: '' });
    } catch {
      setBalance({ data: [], isLoading: false, error: 'Could not load your leave balance.' });
    }
  }, []);

  const loadHistory = useCallback(async () => {
    setHistory((prev) => ({ ...prev, isLoading: true, error: '' }));
    try {
      const data = await getMyLeaves({
        status: statusFilter === 'ALL' ? undefined : statusFilter,
        page,
        size: PAGE_SIZE,
      });
      setHistory({ data, isLoading: false, error: '' });
    } catch {
      setHistory({ data: null, isLoading: false, error: 'Could not load your leave history.' });
    }
  }, [page, statusFilter]);

  useEffect(() => {
    loadBalance();
  }, [loadBalance]);

  useEffect(() => {
    loadHistory();
  }, [loadHistory]);

  // Mirrors the backend's ApplyLeaveRequest validation (@FutureOrPresent,
  // @NotBlank, @Size) so the common error cases never round-trip to the
  // server at all - the server-side check still runs and is the real
  // source of truth, this is purely a UX shortcut.
  function validateForm() {
    const errors = {};
    const today = todayISO();
    if (!form.startDate) errors.startDate = 'Start date is required';
    else if (form.startDate < today) errors.startDate = 'Start date cannot be in the past';

    if (!form.endDate) errors.endDate = 'End date is required';
    else if (form.endDate < today) errors.endDate = 'End date cannot be in the past';
    else if (form.startDate && form.endDate < form.startDate) {
      errors.endDate = 'End date cannot be before start date';
    }

    if (!form.reason.trim()) errors.reason = 'Reason is required';
    else if (form.reason.length > 500) errors.reason = 'Reason cannot exceed 500 characters';

    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  }

  async function handleApply(e) {
    e.preventDefault();
    setSubmitError('');
    setSubmitSuccess('');
    if (!validateForm()) return;

    setIsSubmitting(true);
    try {
      await applyLeave(form);
      setSubmitSuccess('Leave request submitted.');
      setForm(initialFormState);
      setFieldErrors({});
      setPage(0);
      setStatusFilter('ALL');
      loadHistory();
      loadBalance();
    } catch (err) {
      // Surfaces the backend's actual message - e.g. "Insufficient leave
      // balance..." or "...already overlaps with these dates" - rather than
      // a generic failure string, since those messages are specific enough
      // to act on directly.
      const message = err.response?.data?.message || 'Could not submit your leave request.';
      setSubmitError(message);
    } finally {
      setIsSubmitting(false);
    }
  }

  function updateField(field, value) {
    setForm((prev) => ({ ...prev, [field]: value }));
  }

  return (
    <div className="page-shell">
      <section className="balance-section">
        <h2>Leave balance</h2>
        {balance.isLoading && <LoadingSpinner label="Loading balance..." />}
        {balance.error && <ErrorBanner message={balance.error} onRetry={loadBalance} />}
        {!balance.isLoading && !balance.error && (
          <div className="balance-ring-row card">
            {balance.data.length === 0 ? (
              <p className="empty-state-text">No leave balance has been set up for you yet.</p>
            ) : (
              balance.data.map((b) => (
                <LeaveBalanceRing
                  key={b.leaveType}
                  leaveType={b.leaveType}
                  totalDays={b.totalDays}
                  usedDays={b.usedDays}
                  remainingDays={b.remainingDays}
                />
              ))
            )}
          </div>
        )}
      </section>

      <section className="apply-section">
        <h2>Apply for leave</h2>
        <form onSubmit={handleApply} noValidate className="apply-form card">
          {submitError && <ErrorBanner message={submitError} />}
          {submitSuccess && <p className="success-text">{submitSuccess}</p>}

          <div className="apply-form-grid">
            <div className="field">
              <label htmlFor="leaveType">Leave type</label>
              <select id="leaveType" value={form.leaveType} onChange={(e) => updateField('leaveType', e.target.value)}>
                {LEAVE_TYPES.map((type) => (
                  <option key={type} value={type}>{titleCase(type)}</option>
                ))}
              </select>
            </div>

            <div className="field">
              <label htmlFor="startDate">Start date</label>
              <input
                id="startDate"
                type="date"
                min={todayISO()}
                value={form.startDate}
                onChange={(e) => updateField('startDate', e.target.value)}
                className={fieldErrors.startDate ? 'has-error' : ''}
              />
              {fieldErrors.startDate && <span className="field-error">{fieldErrors.startDate}</span>}
            </div>

            <div className="field">
              <label htmlFor="endDate">End date</label>
              <input
                id="endDate"
                type="date"
                min={form.startDate || todayISO()}
                value={form.endDate}
                onChange={(e) => updateField('endDate', e.target.value)}
                className={fieldErrors.endDate ? 'has-error' : ''}
              />
              {fieldErrors.endDate && <span className="field-error">{fieldErrors.endDate}</span>}
            </div>
          </div>

          <div className="field">
            <label htmlFor="reason">Reason</label>
            <textarea
              id="reason"
              rows={3}
              maxLength={500}
              value={form.reason}
              onChange={(e) => updateField('reason', e.target.value)}
              className={fieldErrors.reason ? 'has-error' : ''}
            />
            {fieldErrors.reason && <span className="field-error">{fieldErrors.reason}</span>}
          </div>

          <button type="submit" className="btn btn-primary" disabled={isSubmitting}>
            {isSubmitting ? 'Submitting...' : 'Submit request'}
          </button>
        </form>
      </section>

      <section className="history-section">
        <div className="history-header">
          <h2>Leave history</h2>
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value);
              setPage(0);
            }}
            className="status-filter-select"
          >
            {STATUS_FILTERS.map((s) => (
              <option key={s} value={s}>{s === 'ALL' ? 'All statuses' : titleCase(s)}</option>
            ))}
          </select>
        </div>

        {history.isLoading && <LoadingSpinner label="Loading history..." />}
        {history.error && <ErrorBanner message={history.error} onRetry={loadHistory} />}

        {!history.isLoading && !history.error && history.data && (
          <>
            {history.data.content.length === 0 ? (
              <div className="card empty-state">
                <p className="empty-state-text">
                  No leave requests {statusFilter !== 'ALL' ? `with status ${statusFilter.toLowerCase()}` : 'yet'}.
                </p>
              </div>
            ) : (
              <div className="card table-card">
                <table className="leave-table">
                  <thead>
                    <tr>
                      <th>Type</th>
                      <th>Dates</th>
                      <th>Days</th>
                      <th>Status</th>
                      <th>Applied</th>
                    </tr>
                  </thead>
                  <tbody>
                    {history.data.content.map((leave) => (
                      <tr key={leave.id}>
                        <td>{titleCase(leave.leaveType)}</td>
                        <td>{leave.startDate} &rarr; {leave.endDate}</td>
                        <td className="mono-cell">{leave.numberOfDays}</td>
                        <td><StatusBadge status={leave.status} /></td>
                        <td className="mono-cell">{leave.appliedAt?.slice(0, 10)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}

            <Pagination page={history.data.number} totalPages={history.data.totalPages} onPageChange={setPage} />
          </>
        )}
      </section>
    </div>
  );
}
