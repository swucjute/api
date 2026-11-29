package com.swucjute.api.domain.worship.service;

import com.swucjute.api.domain.worship.dto.WorshipDetailResponse;
import com.swucjute.api.domain.worship.dto.WorshipListItemResponse;
import com.swucjute.api.domain.worship.dto.WorshipSaveRequest;
import com.swucjute.api.domain.worship.entity.Worship;
import com.swucjute.api.domain.worship.entity.WorshipAnnouncement;
import com.swucjute.api.domain.worship.entity.WorshipBulletin;
import com.swucjute.api.domain.worship.entity.WorshipPraise;
import com.swucjute.api.domain.worship.entity.WorshipStatus;
import com.swucjute.api.domain.worship.repository.WorshipAnnouncementRepository;
import com.swucjute.api.domain.worship.repository.WorshipBulletinRepository;
import com.swucjute.api.domain.worship.repository.WorshipPraiseRepository;
import com.swucjute.api.domain.worship.repository.WorshipRepository;
import com.swucjute.api.domain.worship.summary.SummaryPipelineService;
import com.swucjute.api.domain.worship.summary.YoutubeVideoId;
import com.swucjute.api.global.common.PageResponse;
import com.swucjute.api.global.exception.CustomException;
import com.swucjute.api.global.exception.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WorshipService {

  /** 의존성 필드 */
  private final WorshipRepository worshipRepository;

  private final WorshipBulletinRepository worshipBulletinRepository;
  private final WorshipPraiseRepository worshipPraiseRepository;
  private final WorshipAnnouncementRepository worshipAnnouncementRepository;
  private final SummaryPipelineService summaryPipelineService;

  /** Controller-API */
  /* 이번 주/최신 예배 조회 */
  public WorshipDetailResponse getCurrent() {
    Worship worship =
        worshipRepository
            .findFirstByStatusAndDeletedAtIsNullOrderByWorshipAtDesc(WorshipStatus.PUBLISHED)
            .orElseThrow(() -> new CustomException(ErrorCode.WORSHIP_NOT_FOUND));
    return toDetailResponse(worship);
  }

  /*예배 목록/다시보기 조회*/
  public PageResponse<WorshipListItemResponse> getWorships(
      int page, int size, LocalDate from, LocalDate to, String keyword) {
    LocalDateTime fromAt = from == null ? null : from.atStartOfDay();
    LocalDateTime toAt = to == null ? null : to.plusDays(1).atStartOfDay();
    String keywordFilter = (keyword == null || keyword.isBlank()) ? null : keyword.trim();

    Pageable pageable = PageRequest.of(page, size);
    Page<Worship> worships =
        worshipRepository.searchWorships(fromAt, toAt, keywordFilter, pageable);
    return PageResponse.of(worships.map(WorshipListItemResponse::of));
  }

  /*예배 상세 조회 (공개: 게시된 예배만)*/
  public WorshipDetailResponse getWorship(Long worshipId) {
    Worship worship = findWorship(worshipId);
    if (worship.getStatus() != WorshipStatus.PUBLISHED) {
      throw new CustomException(ErrorCode.WORSHIP_NOT_FOUND);
    }
    return toDetailResponse(worship);
  }

  /*예배 상세 조회 (관리자: 임시저장 포함)*/
  public WorshipDetailResponse getAdminWorship(Long worshipId) {
    return toDetailResponse(findWorship(worshipId));
  }

  /*예배 등록*/
  @Transactional
  public WorshipDetailResponse create(WorshipSaveRequest request) {
    Worship worship =
        Worship.create(
            request.sermonTitle(),
            request.worshipAt(),
            request.preacherName(),
            request.verseReference(),
            request.verseText(),
            request.youtubeUrl(),
            extractYoutubeVideoId(request.youtubeUrl()),
            parseStatus(request.status()));
    worshipRepository.save(worship);

    saveBulletins(worship, request.bulletins());
    savePraises(worship, request.praises());
    saveAnnouncements(worship, request.announcements());

    return toDetailResponse(worship);
  }

  /*예배 수정*/
  @Transactional
  public WorshipDetailResponse update(Long worshipId, WorshipSaveRequest request) {
    Worship worship = lockWorship(worshipId);
    String previousVideoId = worship.getYoutubeVideoId();
    worship.update(
        request.sermonTitle(),
        request.worshipAt(),
        request.preacherName(),
        request.verseReference(),
        request.verseText(),
        request.youtubeUrl(),
        extractYoutubeVideoId(request.youtubeUrl()),
        parseStatus(request.status()));

    // 영상이 바뀌면 기존 요약은 더 이상 유효하지 않으므로 무효화하고, 그 외 수정은 편집 이력만 갱신한다.
    if (!Objects.equals(previousVideoId, worship.getYoutubeVideoId())) {
      summaryPipelineService.invalidate(worshipId);
    } else {
      summaryPipelineService.editorialChanged(worshipId);
    }

    replaceBulletins(worship, request.bulletins());
    replacePraises(worship, request.praises());
    replaceAnnouncements(worship, request.announcements());

    return toDetailResponse(worship);
  }

  /*예배 삭제*/
  @Transactional
  public Void delete(Long worshipId) {
    Worship worship = lockWorship(worshipId);
    summaryPipelineService.invalidate(worshipId);
    worship.softDelete(LocalDateTime.now());
    return null;
  }

  /** 내부 메서드 */
  private Worship findWorship(Long worshipId) {
    return worshipRepository
        .findById(worshipId)
        .filter(w -> w.getDeletedAt() == null)
        .orElseThrow(() -> new CustomException(ErrorCode.WORSHIP_NOT_FOUND));
  }

  private Worship lockWorship(Long worshipId) {
    return worshipRepository
        .lockById(worshipId)
        .filter(w -> w.getDeletedAt() == null)
        .orElseThrow(() -> new CustomException(ErrorCode.WORSHIP_NOT_FOUND));
  }

  private WorshipDetailResponse toDetailResponse(Worship worship) {
    List<WorshipBulletin> bulletins =
        worshipBulletinRepository.findByWorshipAndDeletedAtIsNullOrderBySortOrderAsc(worship);
    List<WorshipPraise> praises =
        worshipPraiseRepository.findByWorshipAndDeletedAtIsNullOrderBySortOrderAsc(worship);
    List<WorshipAnnouncement> announcements =
        worshipAnnouncementRepository.findByWorshipAndDeletedAtIsNullOrderBySortOrderAsc(worship);
    boolean hasSummary = summaryPipelineService.hasPublishedSummary(worship.getId());
    return WorshipDetailResponse.of(worship, bulletins, praises, announcements, hasSummary);
  }

  private void saveBulletins(
      Worship worship, List<WorshipSaveRequest.WorshipBulletinRequest> requests) {
    if (requests == null) {
      return;
    }
    for (WorshipSaveRequest.WorshipBulletinRequest r : requests) {
      worshipBulletinRepository.save(
          WorshipBulletin.create(
              worship, toSortOrder(r.sortOrder()), r.imageUrl(), r.mimeType(), r.fileName()));
    }
  }

  private void savePraises(
      Worship worship, List<WorshipSaveRequest.WorshipPraiseRequest> requests) {
    if (requests == null) {
      return;
    }
    for (WorshipSaveRequest.WorshipPraiseRequest r : requests) {
      worshipPraiseRepository.save(
          WorshipPraise.create(
              worship, toSortOrder(r.sortOrder()), r.title(), r.artist(), r.youtubeVideoId()));
    }
  }

  private void saveAnnouncements(
      Worship worship, List<WorshipSaveRequest.WorshipAnnouncementRequest> requests) {
    if (requests == null) {
      return;
    }
    for (WorshipSaveRequest.WorshipAnnouncementRequest r : requests) {
      worshipAnnouncementRepository.save(
          WorshipAnnouncement.create(
              worship,
              toSortOrder(r.sortOrder()),
              r.title(),
              r.content(),
              r.linkUrl(),
              r.linkLabel(),
              Boolean.TRUE.equals(r.afterServiceEvent()),
              null,
              null));
    }
  }

  private void replaceBulletins(
      Worship worship, List<WorshipSaveRequest.WorshipBulletinRequest> requests) {
    LocalDateTime now = LocalDateTime.now();
    worshipBulletinRepository
        .findByWorshipAndDeletedAtIsNullOrderBySortOrderAsc(worship)
        .forEach(b -> b.softDelete(now));
    saveBulletins(worship, requests);
  }

  private void replacePraises(
      Worship worship, List<WorshipSaveRequest.WorshipPraiseRequest> requests) {
    LocalDateTime now = LocalDateTime.now();
    worshipPraiseRepository
        .findByWorshipAndDeletedAtIsNullOrderBySortOrderAsc(worship)
        .forEach(p -> p.softDelete(now));
    savePraises(worship, requests);
  }

  private void replaceAnnouncements(
      Worship worship, List<WorshipSaveRequest.WorshipAnnouncementRequest> requests) {
    LocalDateTime now = LocalDateTime.now();
    worshipAnnouncementRepository
        .findByWorshipAndDeletedAtIsNullOrderBySortOrderAsc(worship)
        .forEach(a -> a.softDelete(now));
    saveAnnouncements(worship, requests);
  }

  private static Short toSortOrder(Integer sortOrder) {
    return sortOrder == null ? 1 : sortOrder.shortValue();
  }

  private WorshipStatus parseStatus(String status) {
    if (status == null || status.isBlank()) {
      return WorshipStatus.PUBLISHED;
    }
    try {
      return WorshipStatus.valueOf(status.trim().toUpperCase());
    } catch (IllegalArgumentException e) {
      throw new CustomException(ErrorCode.INVALID_INPUT);
    }
  }

  /** 요약 파이프라인과 동일한 규칙(HTTPS, 11자 영상 ID, 대소문자 구분)으로 영상 ID를 추출한다. */
  private static String extractYoutubeVideoId(String youtubeUrl) {
    return YoutubeVideoId.parse(youtubeUrl);
  }
}
