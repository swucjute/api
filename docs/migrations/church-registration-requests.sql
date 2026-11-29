-- 교적 등록 요청 (feat/church-registration-request)
-- local/dev는 ddl-auto=update로 자동 생성된다. 기존 DB(prod: ddl-auto=validate)에는 이 스크립트를 한 번 적용한다.
-- pending_member_id: 대기(PENDING) 중일 때만 회원 ID, 처리되면 NULL. UNIQUE로 회원당 대기 요청 1건을 보장한다(NULL은 중복 허용).
CREATE TABLE church_registration_requests (
  id                 BIGINT       NOT NULL AUTO_INCREMENT,
  created_at         DATETIME(6)  NOT NULL,
  updated_at         DATETIME(6)  NOT NULL,
  member_id          BIGINT       NOT NULL,
  pending_member_id  BIGINT       NULL,
  name               VARCHAR(50)  NOT NULL,
  gender             ENUM('FEMALE','MALE') NOT NULL,
  birth_date         DATE         NOT NULL,
  phone_number       VARCHAR(20)  NOT NULL,
  status             ENUM('APPROVED','CANCELLED','PENDING','REJECTED') NOT NULL,
  reject_reason      VARCHAR(500) NULL,
  reviewed_by        BIGINT       NULL,
  reviewed_at        DATETIME(6)  NULL,
  church_member_id   BIGINT       NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_church_registration_pending_member (pending_member_id),
  KEY idx_church_registration_status (status, created_at),
  KEY idx_church_registration_member (member_id),
  CONSTRAINT fk_church_registration_member FOREIGN KEY (member_id) REFERENCES members (id),
  CONSTRAINT fk_church_registration_reviewer FOREIGN KEY (reviewed_by) REFERENCES members (id),
  CONSTRAINT fk_church_registration_church_member FOREIGN KEY (church_member_id) REFERENCES church_members (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
