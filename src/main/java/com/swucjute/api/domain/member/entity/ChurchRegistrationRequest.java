package com.swucjute.api.domain.member.entity;

import com.swucjute.api.global.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 교적 등록 요청. 청년부 등록 조회(church-lookup)에서 교적을 찾지 못한 회원이 조회 입력값 + 성별로 등록을 요청하고, 교적 담당자가 승인하면 교적이 생성(또는
 * 기존 교적에 연결)된다. 승인 후 프로필 등록 시 이 요청의 교적으로 연결된다.
 *
 * <p>{@code pendingMemberId}는 PENDING일 때만 회원 ID를 갖고 처리되면 null이 된다. UNIQUE 제약으로 회원당 대기 요청을 1건으로
 * 보장한다(NULL은 중복 허용).
 */
@Getter
@Entity
@Table(
    name = "church_registration_requests",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_church_registration_pending_member",
            columnNames = "pending_member_id"),
    indexes = {
      @Index(name = "idx_church_registration_status", columnList = "status,created_at"),
      @Index(name = "idx_church_registration_member", columnList = "member_id")
    })
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChurchRegistrationRequest extends BaseEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(
      name = "member_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_church_registration_member"))
  private Member member;

  @Column(name = "pending_member_id")
  private Long pendingMemberId;

  @Column(nullable = false, length = 50)
  private String name;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 10)
  private Gender gender;

  @Column(name = "birth_date", nullable = false)
  private LocalDate birthDate;

  @Column(name = "phone_number", nullable = false, length = 20)
  private String phoneNumber;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private ChurchRegistrationStatus status;

  @Column(name = "reject_reason", length = 500)
  private String rejectReason;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "reviewed_by",
      foreignKey = @ForeignKey(name = "fk_church_registration_reviewer"))
  private Member reviewedBy;

  @Column(name = "reviewed_at")
  private LocalDateTime reviewedAt;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "church_member_id",
      foreignKey = @ForeignKey(name = "fk_church_registration_church_member"))
  private ChurchMember churchMember;

  public static ChurchRegistrationRequest create(
      Member member, String name, Gender gender, LocalDate birthDate, String phoneNumber) {
    ChurchRegistrationRequest request = new ChurchRegistrationRequest();
    request.member = member;
    request.pendingMemberId = member.getId();
    request.name = name;
    request.gender = gender;
    request.birthDate = birthDate;
    request.phoneNumber = phoneNumber;
    request.status = ChurchRegistrationStatus.PENDING;
    return request;
  }

  public boolean isPending() {
    return status == ChurchRegistrationStatus.PENDING;
  }

  public void approve(ChurchMember churchMember, Member reviewer, LocalDateTime now) {
    this.churchMember = churchMember;
    close(ChurchRegistrationStatus.APPROVED, reviewer, now);
  }

  public void reject(String reason, Member reviewer, LocalDateTime now) {
    this.rejectReason = reason;
    close(ChurchRegistrationStatus.REJECTED, reviewer, now);
  }

  public void cancel(LocalDateTime now) {
    close(ChurchRegistrationStatus.CANCELLED, null, now);
  }

  private void close(ChurchRegistrationStatus status, Member reviewer, LocalDateTime now) {
    this.status = status;
    this.pendingMemberId = null;
    this.reviewedBy = reviewer;
    this.reviewedAt = now;
  }
}
