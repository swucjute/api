-- V1: 기준 스키마 (2026-11-30, develop 0bd0661 기준 엔티티로 빈 MariaDB 10.11에 생성 후 덤프)
-- 이후 스키마 변경은 이 파일을 고치지 말고 V2__설명.sql, V3__... 를 추가한다.
-- MongoDB 컬렉션은 Flyway 대상이 아니다.
-- 덤프는 테이블을 이름순으로 만들기 때문에 FK 대상 테이블보다 먼저 나올 수 있어 FK 검사를 잠시 끈다.
SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE `banners` (
  `is_active` bit(1) NOT NULL,
  `sort_order` smallint(6) NOT NULL,
  `community_post_id` bigint(20) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  `display_end_at` datetime(6) DEFAULT NULL,
  `display_start_at` datetime(6) DEFAULT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) NOT NULL,
  `image_url` varchar(500) NOT NULL,
  `landing_url` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_banners_community_post_id` (`community_post_id`),
  KEY `idx_banners_sort_order` (`sort_order`),
  KEY `idx_banners_active` (`is_active`),
  KEY `idx_banners_display_at` (`display_start_at`,`display_end_at`),
  KEY `idx_banners_deleted_at` (`deleted_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `cells` (
  `coach_id` bigint(20) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) NOT NULL,
  `name` varchar(50) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_cells_name` (`name`),
  KEY `idx_cells_coach_id` (`coach_id`),
  CONSTRAINT `fk_cells_coach` FOREIGN KEY (`coach_id`) REFERENCES `coaches` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `church_members` (
  `birth_date` date NOT NULL,
  `cell_id` bigint(20) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) NOT NULL,
  `phone_number` varchar(20) NOT NULL,
  `name` varchar(50) NOT NULL,
  `gender` enum('FEMALE','MALE') NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_church_members_name` (`name`),
  KEY `idx_church_members_birth_date` (`birth_date`),
  KEY `idx_church_members_phone_number` (`phone_number`),
  KEY `idx_church_members_cell_id` (`cell_id`),
  CONSTRAINT `fk_church_members_cell` FOREIGN KEY (`cell_id`) REFERENCES `cells` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `church_registration_requests` (
  `birth_date` date NOT NULL,
  `church_member_id` bigint(20) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `member_id` bigint(20) NOT NULL,
  `pending_member_id` bigint(20) DEFAULT NULL,
  `reviewed_at` datetime(6) DEFAULT NULL,
  `reviewed_by` bigint(20) DEFAULT NULL,
  `updated_at` datetime(6) NOT NULL,
  `phone_number` varchar(20) NOT NULL,
  `name` varchar(50) NOT NULL,
  `reject_reason` varchar(500) DEFAULT NULL,
  `gender` enum('FEMALE','MALE') NOT NULL,
  `status` enum('APPROVED','CANCELLED','PENDING','REJECTED') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_church_registration_pending_member` (`pending_member_id`),
  KEY `idx_church_registration_status` (`status`,`created_at`),
  KEY `idx_church_registration_member` (`member_id`),
  KEY `fk_church_registration_church_member` (`church_member_id`),
  KEY `fk_church_registration_reviewer` (`reviewed_by`),
  CONSTRAINT `fk_church_registration_church_member` FOREIGN KEY (`church_member_id`) REFERENCES `church_members` (`id`),
  CONSTRAINT `fk_church_registration_member` FOREIGN KEY (`member_id`) REFERENCES `members` (`id`),
  CONSTRAINT `fk_church_registration_reviewer` FOREIGN KEY (`reviewed_by`) REFERENCES `members` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `coaches` (
  `created_at` datetime(6) NOT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) NOT NULL,
  `name` varchar(50) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_coaches_name` (`name`),
  KEY `idx_coaches_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `home_notices` (
  `is_active` bit(1) NOT NULL,
  `sort_order` smallint(6) NOT NULL,
  `community_post_id` bigint(20) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  `display_end_at` datetime(6) DEFAULT NULL,
  `display_start_at` datetime(6) DEFAULT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) NOT NULL,
  `title` varchar(150) NOT NULL,
  `image_url` varchar(500) DEFAULT NULL,
  `content` text DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_home_notices_community_post_id` (`community_post_id`),
  KEY `idx_home_notices_title` (`title`),
  KEY `idx_home_notices_active` (`is_active`),
  KEY `idx_home_notices_display_at` (`display_start_at`,`display_end_at`),
  KEY `idx_home_notices_deleted_at` (`deleted_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `member_profiles` (
  `birth_date` date NOT NULL,
  `church_member_id` bigint(20) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `member_id` bigint(20) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `phone_number` varchar(20) NOT NULL,
  `account_number` varchar(40) DEFAULT NULL,
  `name` varchar(50) NOT NULL,
  `position` varchar(50) DEFAULT NULL,
  `profile_image_url` varchar(500) DEFAULT NULL,
  `bank_name` enum('BUSAN','DAEGU','GWANGJU','HANA','IBK','JEJU','JEONBUK','KAKAO','KB','KBANK','KYONGNAM','NH','POST','SAEMAUL','SC','SHINHAN','SHINHYUP','SUHYUP','TOSS','WOORI') DEFAULT NULL,
  `department` enum('COACH','HELPER','PASTOR','YOUTH') NOT NULL,
  `gender` enum('FEMALE','MALE') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_member_profiles_member_id` (`member_id`),
  UNIQUE KEY `uk_member_profiles_church_member_id` (`church_member_id`),
  KEY `idx_member_profiles_name` (`name`),
  KEY `idx_member_profiles_phone_number` (`phone_number`),
  KEY `idx_member_profiles_department` (`department`),
  CONSTRAINT `fk_member_profiles_church_member` FOREIGN KEY (`church_member_id`) REFERENCES `church_members` (`id`),
  CONSTRAINT `fk_member_profiles_member` FOREIGN KEY (`member_id`) REFERENCES `members` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `members` (
  `created_at` datetime(6) NOT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `last_login_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) NOT NULL,
  `email` varchar(100) DEFAULT NULL,
  `provider_user_id` varchar(100) NOT NULL,
  `member_role` enum('ADMIN','EXECUTIVE','LEADER','USER') NOT NULL,
  `provider` enum('APPLE','GOOGLE','KAKAO') NOT NULL,
  `status` enum('ACTIVE','BLOCKED','INACTIVE','PENDING','WITHDRAWN') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_members_provider_user` (`provider`,`provider_user_id`),
  UNIQUE KEY `uk_members_email` (`email`),
  KEY `idx_members_role` (`member_role`),
  KEY `idx_members_status` (`status`),
  KEY `idx_members_deleted_at` (`deleted_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `platform_activities` (
  `comment_count` int(11) NOT NULL,
  `like_count` int(11) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `member_id` bigint(20) NOT NULL,
  `platform_id` bigint(20) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `image_url` varchar(500) DEFAULT NULL,
  `content` text DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_platform_activities_platform` (`platform_id`,`deleted_at`),
  KEY `idx_platform_activities_member` (`member_id`),
  CONSTRAINT `fk_platform_activities_member` FOREIGN KEY (`member_id`) REFERENCES `members` (`id`),
  CONSTRAINT `fk_platform_activities_platform` FOREIGN KEY (`platform_id`) REFERENCES `platforms` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `platform_activity_comments` (
  `activity_id` bigint(20) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `member_id` bigint(20) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `content` varchar(500) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_platform_activity_comments_activity` (`activity_id`,`deleted_at`),
  KEY `fk_platform_activity_comments_member` (`member_id`),
  CONSTRAINT `fk_platform_activity_comments_activity` FOREIGN KEY (`activity_id`) REFERENCES `platform_activities` (`id`),
  CONSTRAINT `fk_platform_activity_comments_member` FOREIGN KEY (`member_id`) REFERENCES `members` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `platform_activity_likes` (
  `activity_id` bigint(20) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `member_id` bigint(20) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_platform_activity_likes_activity_member` (`activity_id`,`member_id`),
  KEY `fk_platform_activity_likes_member` (`member_id`),
  CONSTRAINT `fk_platform_activity_likes_activity` FOREIGN KEY (`activity_id`) REFERENCES `platform_activities` (`id`),
  CONSTRAINT `fk_platform_activity_likes_member` FOREIGN KEY (`member_id`) REFERENCES `members` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `platform_members` (
  `approved_at` datetime(6) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `member_id` bigint(20) NOT NULL,
  `platform_id` bigint(20) NOT NULL,
  `requested_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `rejected_reason` varchar(200) DEFAULT NULL,
  `role` enum('MANAGER','MEMBER','OWNER') NOT NULL,
  `status` enum('APPROVED','PENDING','REJECTED','WITHDRAWN') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_platform_members_platform_member` (`platform_id`,`member_id`),
  KEY `idx_platform_members_member_id` (`member_id`),
  KEY `idx_platform_members_status` (`status`),
  CONSTRAINT `fk_platform_members_member` FOREIGN KEY (`member_id`) REFERENCES `members` (`id`),
  CONSTRAINT `fk_platform_members_platform` FOREIGN KEY (`platform_id`) REFERENCES `platforms` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `platforms` (
  `operating` tinyint(1) NOT NULL DEFAULT 0,
  `recruiting` tinyint(1) NOT NULL DEFAULT 0,
  `created_at` datetime(6) NOT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  `ends_at` datetime(6) DEFAULT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `owner_member_id` bigint(20) NOT NULL,
  `starts_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) NOT NULL,
  `location` varchar(100) DEFAULT NULL,
  `title` varchar(100) NOT NULL,
  `schedule_text` varchar(200) DEFAULT NULL,
  `poster_url` varchar(500) DEFAULT NULL,
  `content` text DEFAULT NULL,
  `etc` text DEFAULT NULL,
  `purpose` text DEFAULT NULL,
  `approval_status` enum('APPROVED','PENDING','REJECTED') NOT NULL,
  `closed_status` enum('CANCELLED','FINISHED') DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_platforms_owner_member_id` (`owner_member_id`),
  KEY `idx_platforms_title` (`title`),
  KEY `idx_platforms_starts_at` (`starts_at`),
  KEY `idx_platforms_ends_at` (`ends_at`),
  KEY `idx_platforms_approval_status` (`approval_status`),
  KEY `idx_platforms_closed_status` (`closed_status`),
  KEY `idx_platforms_deleted_at` (`deleted_at`),
  CONSTRAINT `fk_platforms_owner_member` FOREIGN KEY (`owner_member_id`) REFERENCES `members` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `refresh_tokens` (
  `created_at` datetime(6) NOT NULL,
  `expires_at` datetime(6) NOT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `member_id` bigint(20) NOT NULL,
  `revoked_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) NOT NULL,
  `token_hash` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_refresh_tokens_member_id` (`member_id`),
  UNIQUE KEY `uk_refresh_tokens_token_hash` (`token_hash`),
  KEY `idx_refresh_tokens_expires_at` (`expires_at`),
  KEY `idx_refresh_tokens_revoked_at` (`revoked_at`),
  CONSTRAINT `fk_refresh_tokens_member` FOREIGN KEY (`member_id`) REFERENCES `members` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `schedules` (
  `community_post_id` bigint(20) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  `ends_at` datetime(6) DEFAULT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `starts_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `location` varchar(100) DEFAULT NULL,
  `title` varchar(150) NOT NULL,
  `description` text DEFAULT NULL,
  `schedule_type` enum('ETC','EVENT','MEETING','PLATFORM','WORSHIP') NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_schedules_community_post_id` (`community_post_id`),
  KEY `idx_schedules_title` (`title`),
  KEY `idx_schedules_type` (`schedule_type`),
  KEY `idx_schedules_starts_at` (`starts_at`),
  KEY `idx_schedules_ends_at` (`ends_at`),
  KEY `idx_schedules_deleted_at` (`deleted_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `worship_announcements` (
  `display_end_date` date DEFAULT NULL,
  `display_start_date` date DEFAULT NULL,
  `is_after_service_event` bit(1) NOT NULL,
  `sort_order` smallint(6) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) NOT NULL,
  `worship_id` bigint(20) NOT NULL,
  `link_label` varchar(100) DEFAULT NULL,
  `title` varchar(200) NOT NULL,
  `link_url` varchar(500) DEFAULT NULL,
  `content` text DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_worship_announcements_worship_order` (`worship_id`,`sort_order`),
  KEY `idx_worship_announcements_display_date` (`display_start_date`,`display_end_date`),
  KEY `idx_worship_announcements_deleted_at` (`deleted_at`),
  CONSTRAINT `fk_worship_announcements_worship` FOREIGN KEY (`worship_id`) REFERENCES `worships` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `worship_bulletins` (
  `sort_order` smallint(6) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) NOT NULL,
  `worship_id` bigint(20) NOT NULL,
  `mime_type` varchar(50) NOT NULL,
  `file_name` varchar(200) DEFAULT NULL,
  `image_url` varchar(500) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_worship_bulletins_worship_order` (`worship_id`,`sort_order`),
  KEY `idx_worship_bulletins_deleted_at` (`deleted_at`),
  CONSTRAINT `fk_worship_bulletins_worship` FOREIGN KEY (`worship_id`) REFERENCES `worships` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `worship_praises` (
  `sort_order` smallint(6) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) NOT NULL,
  `worship_id` bigint(20) NOT NULL,
  `youtube_video_id` varchar(50) DEFAULT NULL,
  `artist` varchar(200) DEFAULT NULL,
  `title` varchar(200) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_worship_praises_worship_order` (`worship_id`,`sort_order`),
  KEY `idx_worship_praises_deleted_at` (`deleted_at`),
  CONSTRAINT `fk_worship_praises_worship` FOREIGN KEY (`worship_id`) REFERENCES `worships` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `worship_summary_controls` (
  `editorial_revision` bigint(20) NOT NULL,
  `generation` bigint(20) NOT NULL,
  `worship_id` bigint(20) NOT NULL,
  `active_job_id` varchar(36) DEFAULT NULL,
  `published_version_id` varchar(36) DEFAULT NULL,
  PRIMARY KEY (`worship_id`),
  KEY `fk_summary_control_job` (`active_job_id`),
  KEY `fk_summary_control_version` (`published_version_id`),
  CONSTRAINT `fk_summary_control_job` FOREIGN KEY (`active_job_id`) REFERENCES `worship_summary_jobs` (`id`),
  CONSTRAINT `fk_summary_control_version` FOREIGN KEY (`published_version_id`) REFERENCES `worship_summary_versions` (`id`),
  CONSTRAINT `fk_summary_control_worship` FOREIGN KEY (`worship_id`) REFERENCES `worships` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `worship_summary_jobs` (
  `attempts` int(11) NOT NULL,
  `completed_at` datetime(6) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `editorial_revision` bigint(20) NOT NULL,
  `end_ms` bigint(20) DEFAULT NULL,
  `generation` bigint(20) NOT NULL,
  `input_tokens` bigint(20) NOT NULL,
  `lease_until` datetime(6) DEFAULT NULL,
  `next_run_at` datetime(6) NOT NULL,
  `output_tokens` bigint(20) NOT NULL,
  `start_ms` bigint(20) DEFAULT NULL,
  `worship_id` bigint(20) NOT NULL,
  `provider` varchar(30) NOT NULL,
  `stage` varchar(30) NOT NULL,
  `id` varchar(36) NOT NULL,
  `lease_token` varchar(36) DEFAULT NULL,
  `error_code` varchar(50) DEFAULT NULL,
  `transcript_doc_id` varchar(50) DEFAULT NULL,
  `video_id` varchar(50) NOT NULL,
  `model` varchar(100) NOT NULL,
  `requested_by` varchar(100) NOT NULL,
  `state` enum('CANCELLED','DONE','FAILED','PROCESSING','QUEUED','RETRY_WAIT') NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_summary_job_due` (`state`,`next_run_at`),
  KEY `idx_summary_job_worship` (`worship_id`,`created_at`),
  CONSTRAINT `fk_summary_job_worship` FOREIGN KEY (`worship_id`) REFERENCES `worships` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `worship_summary_versions` (
  `worship_date` date DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `end_ms` bigint(20) DEFAULT NULL,
  `generation` bigint(20) NOT NULL,
  `start_ms` bigint(20) DEFAULT NULL,
  `worship_id` bigint(20) NOT NULL,
  `prompt_version` varchar(30) NOT NULL,
  `source` varchar(30) NOT NULL,
  `id` varchar(36) NOT NULL,
  `job_id` varchar(36) DEFAULT NULL,
  `date_source` varchar(40) DEFAULT NULL,
  `cardnews_doc_id` varchar(50) DEFAULT NULL,
  `transcript_doc_id` varchar(50) DEFAULT NULL,
  `created_by` varchar(100) NOT NULL,
  `model` varchar(100) DEFAULT NULL,
  `prayer_summary` text DEFAULT NULL,
  `prayer_topics` text DEFAULT NULL,
  `preacher_name` text DEFAULT NULL,
  `sermon_summary` text NOT NULL,
  `sermon_title` text DEFAULT NULL,
  `verse_reference` text DEFAULT NULL,
  `weekly_content` longtext DEFAULT NULL,
  `youtube_title` text DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_summary_version_job` (`job_id`),
  KEY `idx_summary_version_worship` (`worship_id`,`created_at`),
  CONSTRAINT `fk_summary_version_job` FOREIGN KEY (`job_id`) REFERENCES `worship_summary_jobs` (`id`),
  CONSTRAINT `fk_summary_version_worship` FOREIGN KEY (`worship_id`) REFERENCES `worships` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `worships` (
  `created_at` datetime(6) NOT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) NOT NULL,
  `worship_at` datetime(6) NOT NULL,
  `preacher_name` varchar(50) DEFAULT NULL,
  `youtube_video_id` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT NULL,
  `verse_reference` varchar(100) DEFAULT NULL,
  `sermon_title` varchar(150) NOT NULL,
  `youtube_url` varchar(500) DEFAULT NULL,
  `verse_text` text DEFAULT NULL,
  `status` enum('DRAFT','HIDDEN','PUBLISHED') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_worships_youtube_video_id` (`youtube_video_id`),
  KEY `idx_worships_sermon_title` (`sermon_title`),
  KEY `idx_worships_worship_at` (`worship_at`),
  KEY `idx_worships_youtube_video_id` (`youtube_video_id`),
  KEY `idx_worships_status_worship_at` (`status`,`worship_at`),
  KEY `idx_worships_deleted_at` (`deleted_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `youtube_discoveries` (
  `checks` int(11) NOT NULL,
  `first_seen_at` datetime(6) NOT NULL,
  `last_checked_at` datetime(6) NOT NULL,
  `published_at` datetime(6) NOT NULL,
  `worship_at` datetime(6) NOT NULL,
  `worship_id` bigint(20) DEFAULT NULL,
  `video_id` varchar(11) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
  `channel_id` varchar(50) NOT NULL,
  `reason` varchar(80) DEFAULT NULL,
  `youtube_title` text NOT NULL,
  `state` enum('IMPORTED','REVIEW_REQUIRED','SKIPPED','WAITING') NOT NULL,
  PRIMARY KEY (`video_id`),
  KEY `idx_youtube_discovery_state` (`state`,`first_seen_at`),
  KEY `fk_youtube_discovery_worship` (`worship_id`),
  CONSTRAINT `fk_youtube_discovery_worship` FOREIGN KEY (`worship_id`) REFERENCES `worships` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `youtube_discovery_state` (
  `requested` bit(1) NOT NULL,
  `id` bigint(20) NOT NULL,
  `last_completed_at` datetime(6) DEFAULT NULL,
  `last_started_at` datetime(6) DEFAULT NULL,
  `lease_until` datetime(6) DEFAULT NULL,
  `next_run_at` datetime(6) DEFAULT NULL,
  `lease_token` varchar(36) DEFAULT NULL,
  `last_error` varchar(80) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

SET FOREIGN_KEY_CHECKS = 1;
