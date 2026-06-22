import axiosInstance from '../api/axiosInstance';

export async function applyLeave({ leaveType, startDate, endDate, reason }) {
  const { data } = await axiosInstance.post('/leaves/apply', { leaveType, startDate, endDate, reason });
  return data;
}

export async function getMyLeaves({ status, from, to, page = 0, size = 5 } = {}) {
  const { data } = await axiosInstance.get('/leaves/my', {
    params: { status, from, to, page, size },
  });
  return data; // Spring Page<LeaveResponse>
}

export async function getPendingApprovals({ page = 0, size = 10 } = {}) {
  const { data } = await axiosInstance.get('/leaves/pending', { params: { page, size } });
  return data;
}

export async function approveLeave(id) {
  const { data } = await axiosInstance.put(`/leaves/${id}/approve`);
  return data;
}

export async function rejectLeave(id, remarks) {
  const { data } = await axiosInstance.put(`/leaves/${id}/reject`, { remarks });
  return data;
}

export async function getLeaveBalance(year) {
  const { data } = await axiosInstance.get('/leaves/balance', { params: { year } });
  return data; // LeaveBalanceResponse[]
}
