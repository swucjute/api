-- V2: 역할·권한 (권한 2단계)
--   roles / role_permissions: 역할과 역할별 권한 코드
--   member_roles: 회원↔역할 부여 이력 (active_key UNIQUE로 중복 부여 방지, 회수 시 NULL)
--   authz_audit_logs: 권한 변경 이력 (append-only)
-- 기본 역할 데이터와 최초 최고관리자(기존 member_role=ADMIN) 지정은 서버 시작 시 RoleCatalogInitializer가 수행한다
-- (기본 역할 정의는 BuiltInRole 한 곳에만 둔다). 이 파일은 같은 방식(엔티티 → 빈 MariaDB 생성 → 덤프)으로 만들었다.
SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE `roles` (
  `is_built_in` bit(1) NOT NULL,
  `is_protected` bit(1) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) NOT NULL,
  `code` varchar(50) NOT NULL,
  `name` varchar(100) NOT NULL,
  `description` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_roles_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `role_permissions` (
  `role_id` bigint(20) NOT NULL,
  `permission` varchar(50) NOT NULL,
  PRIMARY KEY (`role_id`,`permission`),
  CONSTRAINT `fk_role_permissions_role` FOREIGN KEY (`role_id`) REFERENCES `roles` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `member_roles` (
  `created_at` datetime(6) NOT NULL,
  `expires_at` datetime(6) DEFAULT NULL,
  `granted_by` bigint(20) DEFAULT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `member_id` bigint(20) NOT NULL,
  `revoked_at` datetime(6) DEFAULT NULL,
  `revoked_by` bigint(20) DEFAULT NULL,
  `role_id` bigint(20) NOT NULL,
  `scope_id` bigint(20) DEFAULT NULL,
  `updated_at` datetime(6) NOT NULL,
  `active_key` varchar(100) DEFAULT NULL,
  `scope_type` varchar(20) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_member_roles_active` (`active_key`),
  KEY `idx_member_roles_member` (`member_id`,`revoked_at`),
  KEY `fk_member_roles_granted_by` (`granted_by`),
  KEY `fk_member_roles_revoked_by` (`revoked_by`),
  KEY `fk_member_roles_role` (`role_id`),
  CONSTRAINT `fk_member_roles_granted_by` FOREIGN KEY (`granted_by`) REFERENCES `members` (`id`),
  CONSTRAINT `fk_member_roles_member` FOREIGN KEY (`member_id`) REFERENCES `members` (`id`),
  CONSTRAINT `fk_member_roles_revoked_by` FOREIGN KEY (`revoked_by`) REFERENCES `members` (`id`),
  CONSTRAINT `fk_member_roles_role` FOREIGN KEY (`role_id`) REFERENCES `roles` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `authz_audit_logs` (
  `actor_member_id` bigint(20) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `target_member_id` bigint(20) DEFAULT NULL,
  `role_code` varchar(50) DEFAULT NULL,
  `detail` varchar(1000) DEFAULT NULL,
  `action` varchar(40) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_authz_audit_logs_target` (`target_member_id`,`created_at`),
  KEY `idx_authz_audit_logs_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

SET FOREIGN_KEY_CHECKS = 1;
