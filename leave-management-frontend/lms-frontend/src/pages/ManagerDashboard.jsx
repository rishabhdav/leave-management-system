import React, { useState, useEffect, useCallback } from 'react';
import { getPendingApprovals, approveLeave, rejectLeave } from '../services/leaveService';
import StatusBadge from '../components/StatusBadge.jsx';
import LoadingSpinner from '../components/LoadingSpinner.jsx';
import ErrorBanner from '../components/ErrorBanner.jsx';
import Modal from '../components/Modal.jsx';
import Pagination from '../components/Pagination.jsx';
import './ManagerDashboard.css';

const PAGE_SIZE = 10;

export default function ManagerDashboard() {
  const [list, setList] = useState({ data: null, isLoading: true, error: '' });
  const [page, setPage] = useState(0);
  // id of the row currently mid-approve, so only that row's buttons disable
  // (instead of locking the whole list while one approval is in flight).
  const [actioningId, setActioningId] = useState(null);
  const [rejectTarget, setRejectTarget] = useState(null);
  const [actionError, setActionError] = useState('');

  const loadPending = useCallback(async () => {
    setList((prev) => ({ ...prev, isLoading: true, error: '' }));
    try {
      const data = await getPendingApprovals({ page, size: PAGE_SIZE });
      setList({ data, isLoading: false, error: '' });
    } catch {
      setList({ data: null, isLoading: false, error: 'Could not load pending approvals.' });
    }
  }, [page]);

  useEffect(() => {
    loadPending();
  }, [loadPending]);

  async function handleApprove(leave) {
    setActionError('');
    setActioningId(leave.id);
    try {
      await approveLeave(leave.id);
      loadPending();
    } catch (err) {
      // Covers the IDOR/race cases the backend guards against - e.g. another
      // tab already approved this request, or it's not actually this
      // manager's direct report - by just showing the server's message.
      setActionError(err.response?.data?.message || `Could not approve ${leave.employeeName}'s request.`);
    } finally {
      setActioningId(null);
    }
  }

  function openRejectModal(leave) {
    setActionError('');
    setRejectTarget(leave);
  }

  return (
    <div className="page-shell">
      <h2 className="approvals-title">Pending approvals</h2>

      {actionError && <ErrorBanner message={actionError} />}

      {list.isLoading && <LoadingSpinner label="Loading approvals..." />}
      {list.error && <ErrorBanner message={list.error} onRetry={loadPending} />}

      {!list.isLoading && !list.error && list.data && (
        <>
          {list.data.content.length === 0 ? (
            <div className="card empty-state">
              <p className="empty-state-text">No pending leave requests from your team right now.</p>
            </div>
          ) : (
            <div className="approval-list">
              {list.data.content.map((leave) => (
                <div key={leave.id} className="card approval-row">
                  <div className="approval-main">
                    <div className="approval-employee">{leave.employeeName}</div>
                    <div className="approval-meta">
                      <span>{leave.leaveType}</span>
                      <span className="approval-dot">&middot;</span>
                      <span>{leave.startDate} &rarr; {leave.endDate}</span>
                      <span className="approval-dot">&middot;</span>
                      <span className="mono-cell">
                        {leave.numberOfDays} day{leave.numberOfDays > 1 ? 's' : ''}
                      </span>
                    </div>
                    {leave.reason && <p className="approval-reason">&ldquo;{leave.reason}&rdquo;</p>}
                  </div>
                  <div className="approval-actions">
                    <StatusBadge status={leave.status} />
                    <button
                      type="button"
                      className="btn btn-primary btn-sm"
                      disabled={actioningId === leave.id}
                      onClick={() => handleApprove(leave)}
                    >
                      {actioningId === leave.id ? 'Approving...' : 'Approve'}
                    </button>
                    <button
                      type="button"
                      className="btn btn-danger btn-sm"
                      disabled={actioningId === leave.id}
                      onClick={() => openRejectModal(leave)}
                    >
                      Reject
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}

          <Pagination page={list.data.number} totalPages={list.data.totalPages} onPageChange={setPage} />
        </>
      )}

      {rejectTarget && (
        <RejectModal
          leave={rejectTarget}
          onClose={() => setRejectTarget(null)}
          onRejected={() => {
            setRejectTarget(null);
            loadPending();
          }}
          onError={setActionError}
        />
      )}
    </div>
  );
}

function RejectModal({ leave, onClose, onRejected, onError }) {
  const [remarks, setRemarks] = useState('');
  const [error, setError] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function handleSubmit(e) {
    e.preventDefault();
    // Mirrors the backend's RejectLeaveRequest @Size(min = 5) constraint.
    if (remarks.trim().length < 5) {
      setError('Please add at least 5 characters explaining the rejection.');
      return;
    }
    setIsSubmitting(true);
    try {
      await rejectLeave(leave.id, remarks.trim());
      onRejected();
    } catch (err) {
      const message = err.response?.data?.message || 'Could not reject this request.';
      onClose();
      onError(message);
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <Modal title={`Reject ${leave.employeeName}'s request`} onClose={onClose}>
      <form onSubmit={handleSubmit} noValidate className="reject-form">
        <p className="reject-summary">
          {leave.leaveType} &middot; {leave.startDate} &rarr; {leave.endDate} &middot; {leave.numberOfDays} day
          {leave.numberOfDays > 1 ? 's' : ''}
        </p>
        <div className="field">
          <label htmlFor="remarks">Reason for rejection</label>
          <textarea
            id="remarks"
            rows={3}
            maxLength={500}
            value={remarks}
            onChange={(e) => setRemarks(e.target.value)}
            className={error ? 'has-error' : ''}
            autoFocus
          />
          {error && <span className="field-error">{error}</span>}
        </div>
        <div className="reject-form-actions">
          <button type="button" className="btn btn-ghost" onClick={onClose} disabled={isSubmitting}>
            Cancel
          </button>
          <button type="submit" className="btn btn-danger" disabled={isSubmitting}>
            {isSubmitting ? 'Rejecting...' : 'Reject request'}
          </button>
        </div>
      </form>
    </Modal>
  );
}
