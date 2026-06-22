package com.leavemgmt.repository;

import com.leavemgmt.entity.LeaveBalance;
import com.leavemgmt.entity.enums.LeaveType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, Long> {

    Optional<LeaveBalance> findByUser_IdAndLeaveTypeAndYear(Long userId, LeaveType leaveType, int year);

    List<LeaveBalance> findByUser_IdAndYear(Long userId, int year);
}
