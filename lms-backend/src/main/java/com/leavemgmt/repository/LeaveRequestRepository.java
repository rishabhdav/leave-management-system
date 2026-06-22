package com.leavemgmt.repository;

import com.leavemgmt.entity.LeaveRequest;
import com.leavemgmt.entity.enums.LeaveStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long>,
        JpaSpecificationExecutor<LeaveRequest> {

    Page<LeaveRequest> findByUser_Manager_IdAndStatus(Long managerId, LeaveStatus status, Pageable pageable);

    /**
     * Overlap check at the service layer. MySQL has no native range-exclusion
     * constraint (unlike e.g. Postgres' EXCLUDE USING gist), so this query
     * plus a row-level lock on the balance row (see LeaveServiceImpl) is the
     * practical way to prevent double-booking under concurrent requests.
     */
    @Query("SELECT COUNT(l) > 0 FROM LeaveRequest l WHERE l.user.id = :userId " +
            "AND l.status IN ('PENDING','APPROVED') " +
            "AND l.startDate <= :endDate AND l.endDate >= :startDate")
    boolean existsOverlappingLeave(@Param("userId") Long userId,
                                    @Param("startDate") LocalDate startDate,
                                    @Param("endDate") LocalDate endDate);
}
