package com.swucjute.api.domain.role.repository;

import com.swucjute.api.domain.role.entity.RoleAssignment;
import com.swucjute.api.global.security.authz.Permission;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoleAssignmentRepository extends JpaRepository<RoleAssignment, Long> {

  String ACTIVE = "a.revokedAt is null and (a.expiresAt is null or a.expiresAt > :now)";

  /** 회원의 전역(GLOBAL) 유효 권한. 인증 필터가 매 요청 조회한다. 범위(CELL) 권한은 대상별로 따로 검사한다. */
  @Query(
      "select distinct p from RoleAssignment a join a.role r join r.permissions p"
          + " where a.member.id = :memberId and a.scopeType ="
          + " com.swucjute.api.domain.role.entity.RoleScope.GLOBAL and "
          + ACTIVE)
  Set<Permission> findActiveGlobalPermissions(
      @Param("memberId") Long memberId, @Param("now") LocalDateTime now);

  @Query(
      "select a from RoleAssignment a join fetch a.role where a.member.id = :memberId and "
          + ACTIVE
          + " order by a.id")
  List<RoleAssignment> findActiveByMember(
      @Param("memberId") Long memberId, @Param("now") LocalDateTime now);

  @Query(
      "select count(a) > 0 from RoleAssignment a where a.member.id = :memberId and a.role.code ="
          + " :roleCode and "
          + ACTIVE)
  boolean hasActiveRole(
      @Param("memberId") Long memberId,
      @Param("roleCode") String roleCode,
      @Param("now") LocalDateTime now);

  /** 차단·탈퇴되지 않은 회원 기준으로 역할의 유효 보유자 수 (마지막 최고관리자 보호용). */
  @Query(
      "select count(distinct a.member.id) from RoleAssignment a where a.role.code = :roleCode and"
          + " a.member.status = com.swucjute.api.domain.member.entity.MemberStatus.ACTIVE and"
          + " a.member.deletedAt is null and "
          + ACTIVE)
  long countActiveHolders(@Param("roleCode") String roleCode, @Param("now") LocalDateTime now);

  @Query("select count(a) from RoleAssignment a where a.role.id = :roleId and " + ACTIVE)
  long countActiveByRole(@Param("roleId") Long roleId, @Param("now") LocalDateTime now);

  /** 역할의 유효 보유자 (역할별 담당자 목록). */
  @Query(
      "select a from RoleAssignment a join fetch a.role join fetch a.member where a.role.code ="
          + " :roleCode and "
          + ACTIVE
          + " order by a.id")
  List<RoleAssignment> findActiveByRoleCode(
      @Param("roleCode") String roleCode, @Param("now") LocalDateTime now);

  /** 회수된 것까지 포함한 부여 이력 존재 여부 (이력이 있는 역할은 삭제하지 않는다). */
  boolean existsByRoleId(Long roleId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select a from RoleAssignment a join fetch a.role where a.id = :id")
  Optional<RoleAssignment> lockById(@Param("id") Long id);
}
