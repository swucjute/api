-- 플랫폼 활동기록 테이블을 다른 도메인과 같은 규칙으로 정리한다 (refactor/fix 브랜치: fix/church-lookup-privacy)
--   tb_platform_activity(_comment/_like) → platform_activities / platform_activity_comments / platform_activity_likes
--   create_date/update_date → created_at/updated_at (BaseEntity), user_id → member_id, delete_yn('Y'/'N') → deleted_at
-- 기존 데이터를 보존한다. **새 코드를 배포하기 전에 한 번 적용**한다(먼저 배포하면 ddl-auto=update가 빈 새 테이블을 만든다).
-- MariaDB DDL은 트랜잭션으로 롤백되지 않으므로 백업 후 적용한다.

-- 1) FK 해제 (컬럼·테이블 이름 변경 후 새 이름으로 다시 건다)
ALTER TABLE tb_platform_activity_like
  DROP FOREIGN KEY fk_platform_activity_like_activity,
  DROP FOREIGN KEY fk_platform_activity_like_user;
ALTER TABLE tb_platform_activity_comment
  DROP FOREIGN KEY fk_platform_activity_comment_activity,
  DROP FOREIGN KEY fk_platform_activity_comment_user;
ALTER TABLE tb_platform_activity
  DROP FOREIGN KEY fk_platform_activity_platform,
  DROP FOREIGN KEY fk_platform_activity_user;

-- 2) 테이블 이름
RENAME TABLE tb_platform_activity TO platform_activities,
             tb_platform_activity_comment TO platform_activity_comments,
             tb_platform_activity_like TO platform_activity_likes;

-- 3) 게시글
ALTER TABLE platform_activities
  CHANGE create_date created_at DATETIME(6) NOT NULL,
  CHANGE update_date updated_at DATETIME(6) NOT NULL,
  CHANGE user_id member_id BIGINT NOT NULL,
  ADD COLUMN deleted_at DATETIME(6) NULL;
UPDATE platform_activities SET deleted_at = updated_at WHERE delete_yn = 'Y';
ALTER TABLE platform_activities
  DROP COLUMN delete_yn,
  DROP INDEX fk_platform_activity_platform,
  DROP INDEX fk_platform_activity_user,
  ADD INDEX idx_platform_activities_platform (platform_id, deleted_at),
  ADD INDEX idx_platform_activities_member (member_id),
  ADD CONSTRAINT fk_platform_activities_platform FOREIGN KEY (platform_id) REFERENCES platforms (id),
  ADD CONSTRAINT fk_platform_activities_member FOREIGN KEY (member_id) REFERENCES members (id);

-- 4) 댓글
ALTER TABLE platform_activity_comments
  CHANGE create_date created_at DATETIME(6) NOT NULL,
  CHANGE update_date updated_at DATETIME(6) NOT NULL,
  CHANGE user_id member_id BIGINT NOT NULL,
  ADD COLUMN deleted_at DATETIME(6) NULL;
UPDATE platform_activity_comments SET deleted_at = updated_at WHERE delete_yn = 'Y';
ALTER TABLE platform_activity_comments
  DROP COLUMN delete_yn,
  DROP INDEX fk_platform_activity_comment_activity,
  DROP INDEX fk_platform_activity_comment_user,
  ADD INDEX idx_platform_activity_comments_activity (activity_id, deleted_at),
  ADD INDEX fk_platform_activity_comments_member (member_id),
  ADD CONSTRAINT fk_platform_activity_comments_activity FOREIGN KEY (activity_id) REFERENCES platform_activities (id),
  ADD CONSTRAINT fk_platform_activity_comments_member FOREIGN KEY (member_id) REFERENCES members (id);

-- 5) 좋아요 (updated_at 추가: BaseEntity)
ALTER TABLE platform_activity_likes
  CHANGE create_date created_at DATETIME(6) NOT NULL,
  CHANGE user_id member_id BIGINT NOT NULL,
  ADD COLUMN updated_at DATETIME(6) NULL;
UPDATE platform_activity_likes SET updated_at = created_at;
ALTER TABLE platform_activity_likes
  MODIFY updated_at DATETIME(6) NOT NULL,
  DROP INDEX uk_platform_activity_like_activity_user,
  DROP INDEX fk_platform_activity_like_user,
  ADD UNIQUE KEY uk_platform_activity_likes_activity_member (activity_id, member_id),
  ADD INDEX fk_platform_activity_likes_member (member_id),
  ADD CONSTRAINT fk_platform_activity_likes_activity FOREIGN KEY (activity_id) REFERENCES platform_activities (id),
  ADD CONSTRAINT fk_platform_activity_likes_member FOREIGN KEY (member_id) REFERENCES members (id);
