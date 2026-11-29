package com.swucjute.api.domain.role.repository;

import com.swucjute.api.domain.role.entity.AuthzAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthzAuditLogRepository extends JpaRepository<AuthzAuditLog, Long> {

  Page<AuthzAuditLog> findAllByOrderByIdDesc(Pageable pageable);

  Page<AuthzAuditLog> findByTargetMemberIdOrderByIdDesc(Long targetMemberId, Pageable pageable);
}
