package com.swucjute.api.domain.platformactivity.service;

import com.swucjute.api.domain.member.entity.Member;
import com.swucjute.api.domain.member.entity.MemberProfile;
import com.swucjute.api.domain.member.repository.MemberProfileRepository;
import com.swucjute.api.domain.member.repository.MemberRepository;
import com.swucjute.api.domain.platform.entity.Platform;
import com.swucjute.api.domain.platform.repository.PlatformRepository;
import com.swucjute.api.domain.platformactivity.dto.request.PlatformActivityCommentRequest;
import com.swucjute.api.domain.platformactivity.dto.request.PlatformActivityCreateRequest;
import com.swucjute.api.domain.platformactivity.dto.request.PlatformActivityUpdateRequest;
import com.swucjute.api.domain.platformactivity.dto.response.PlatformActivityCommentResponse;
import com.swucjute.api.domain.platformactivity.dto.response.PlatformActivityDetailResponse;
import com.swucjute.api.domain.platformactivity.dto.response.PlatformActivityLikeResponse;
import com.swucjute.api.domain.platformactivity.dto.response.PlatformActivitySummaryResponse;
import com.swucjute.api.domain.platformactivity.entity.PlatformActivity;
import com.swucjute.api.domain.platformactivity.entity.PlatformActivityComment;
import com.swucjute.api.domain.platformactivity.entity.PlatformActivityLike;
import com.swucjute.api.domain.platformactivity.repository.PlatformActivityCommentRepository;
import com.swucjute.api.domain.platformactivity.repository.PlatformActivityLikeRepository;
import com.swucjute.api.domain.platformactivity.repository.PlatformActivityRepository;
import com.swucjute.api.global.common.PageResponse;
import com.swucjute.api.global.exception.CustomException;
import com.swucjute.api.global.exception.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlatformActivityService {

  private static final String NOT_DELETED = "N";

  private final PlatformActivityRepository activityRepository;
  private final PlatformActivityCommentRepository commentRepository;
  private final PlatformActivityLikeRepository likeRepository;
  private final MemberRepository memberRepository;
  private final MemberProfileRepository memberProfileRepository;
  private final PlatformRepository platformRepository;

  /** 활동 게시글 목록. platformId가 있으면 해당 플랫폼 게시글만 조회한다. viewerId(비로그인 시 null)로 likedByMe를 계산한다. */
  public PageResponse<PlatformActivitySummaryResponse> getActivities(
      Long platformId, int page, int size, Long viewerId) {
    PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createDate"));
    Page<PlatformActivity> activities =
        platformId == null
            ? activityRepository.findByDeleteYn(NOT_DELETED, pageable)
            : activityRepository.findByPlatformIdAndDeleteYn(platformId, NOT_DELETED, pageable);

    Map<Long, MemberProfile> profiles =
        profilesByMembers(activities.getContent().stream().map(PlatformActivity::getUser).toList());
    Set<Long> likedIds = likedActivityIds(viewerId, activities.getContent());

    Page<PlatformActivitySummaryResponse> mapped =
        activities.map(
            activity -> toSummary(activity, profiles, likedIds.contains(activity.getId())));
    return PageResponse.of(mapped);
  }

  public PlatformActivityDetailResponse getActivity(Long activityId, Long viewerId) {
    PlatformActivity activity = findActivity(activityId);
    Map<Long, MemberProfile> profiles = profilesByMembers(List.of(activity.getUser()));

    List<PlatformActivityComment> comments =
        commentRepository.findByActivityAndDeleteYnOrderByCreateDateAsc(activity, NOT_DELETED);
    Map<Long, MemberProfile> profilesWithComments =
        profilesByMembers(
            java.util.stream.Stream.concat(
                    java.util.stream.Stream.of(activity.getUser()),
                    comments.stream().map(PlatformActivityComment::getUser))
                .toList());

    List<PlatformActivityCommentResponse> commentResponses =
        comments.stream().map(comment -> toComment(comment, profilesWithComments)).toList();

    boolean likedByMe =
        viewerId != null && likeRepository.existsByActivityIdAndUserId(activityId, viewerId);

    return new PlatformActivityDetailResponse(
        activity.getId(),
        activity.getPlatform().getId(),
        activity.getPlatform().getTitle(),
        activity.getImageUrl(),
        activity.getContent(),
        writerName(activity.getUser(), profilesWithComments),
        activity.getCreateDate(),
        activity.getLikeCount(),
        activity.getCommentCount(),
        likedByMe,
        commentResponses);
  }

  @Transactional
  public PlatformActivitySummaryResponse create(
      Long memberId, PlatformActivityCreateRequest request) {
    Member member = findMember(memberId);
    Platform platform =
        platformRepository
            .findByIdAndDeletedAtIsNull(request.platformId())
            .orElseThrow(() -> new CustomException(ErrorCode.PLATFORM_NOT_FOUND));

    PlatformActivity activity =
        PlatformActivity.create(platform, member, request.imageUrl(), request.content());
    activityRepository.save(activity);

    MemberProfile profile = memberProfileRepository.findByMember(member).orElse(null);
    return toSummary(activity, profileMap(memberId, profile), false);
  }

  @Transactional
  public PlatformActivitySummaryResponse update(
      Long activityId, Long memberId, PlatformActivityUpdateRequest request) {
    PlatformActivity activity = findActivityByWriter(activityId, memberId);
    activity.update(request.imageUrl(), request.content());

    MemberProfile profile = memberProfileRepository.findByMember(activity.getUser()).orElse(null);
    boolean likedByMe = likeRepository.existsByActivityIdAndUserId(activityId, memberId);
    return toSummary(activity, profileMap(memberId, profile), likedByMe);
  }

  @Transactional
  public Void delete(Long activityId, Long memberId) {
    PlatformActivity activity = findActivityByWriter(activityId, memberId);
    activity.softDelete();
    return null;
  }

  @Transactional
  public Void addLike(Long activityId, Long memberId) {
    PlatformActivity activity = findActivity(activityId);
    Member member = findMember(memberId);
    if (!likeRepository.existsByActivityIdAndUserId(activityId, memberId)) {
      likeRepository.save(PlatformActivityLike.create(activity, member));
      activity.increaseLikeCount();
    }
    return null;
  }

  @Transactional
  public Void removeLike(Long activityId, Long memberId) {
    PlatformActivity activity = findActivity(activityId);
    likeRepository
        .findByActivityIdAndUserId(activityId, memberId)
        .ifPresent(
            like -> {
              likeRepository.delete(like);
              activity.decreaseLikeCount();
            });
    return null;
  }

  public List<PlatformActivityLikeResponse> getLikes(Long activityId) {
    PlatformActivity activity = findActivity(activityId);
    List<PlatformActivityLike> likes = likeRepository.findByActivity(activity);
    Map<Long, MemberProfile> profiles =
        profilesByMembers(likes.stream().map(PlatformActivityLike::getUser).toList());
    return likes.stream()
        .map(
            like ->
                new PlatformActivityLikeResponse(
                    like.getUser().getId(), writerName(like.getUser(), profiles)))
        .toList();
  }

  @Transactional
  public PlatformActivityCommentResponse createComment(
      Long activityId, Long memberId, PlatformActivityCommentRequest request) {
    PlatformActivity activity = findActivity(activityId);
    Member member = findMember(memberId);
    PlatformActivityComment comment =
        commentRepository.save(PlatformActivityComment.create(activity, member, request.content()));
    activity.increaseCommentCount();
    return toComment(
        comment, profileMap(memberId, memberProfileRepository.findByMember(member).orElse(null)));
  }

  @Transactional
  public PlatformActivityCommentResponse updateComment(
      Long commentId, Long memberId, PlatformActivityCommentRequest request) {
    PlatformActivityComment comment =
        commentRepository
            .findByIdAndUserIdAndDeleteYn(commentId, memberId, NOT_DELETED)
            .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));
    comment.update(request.content());
    return toComment(
        comment,
        profileMap(memberId, memberProfileRepository.findByMember(comment.getUser()).orElse(null)));
  }

  @Transactional
  public Void deleteComment(Long commentId, Long memberId) {
    PlatformActivityComment comment =
        commentRepository
            .findByIdAndUserIdAndDeleteYn(commentId, memberId, NOT_DELETED)
            .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));
    comment.softDelete();
    comment.getActivity().decreaseCommentCount();
    return null;
  }

  private PlatformActivity findActivity(Long activityId) {
    return activityRepository
        .findByIdAndDeleteYn(activityId, NOT_DELETED)
        .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));
  }

  private PlatformActivity findActivityByWriter(Long activityId, Long memberId) {
    return activityRepository
        .findByIdAndUserIdAndDeleteYn(activityId, memberId, NOT_DELETED)
        .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));
  }

  private Member findMember(Long memberId) {
    return memberRepository
        .findById(memberId)
        .filter(member -> !member.isWithdrawn())
        .orElseThrow(() -> new CustomException(ErrorCode.MEMBER_NOT_FOUND));
  }

  private Map<Long, MemberProfile> profilesByMembers(List<Member> members) {
    if (members.isEmpty()) {
      return Map.of();
    }
    return memberProfileRepository.findByMemberIn(members).stream()
        .collect(Collectors.toMap(profile -> profile.getMember().getId(), Function.identity()));
  }

  private Set<Long> likedActivityIds(Long viewerId, List<PlatformActivity> activities) {
    if (viewerId == null || activities.isEmpty()) {
      return Set.of();
    }
    return Set.copyOf(
        likeRepository.findLikedActivityIds(
            viewerId, activities.stream().map(PlatformActivity::getId).toList()));
  }

  private PlatformActivitySummaryResponse toSummary(
      PlatformActivity activity, Map<Long, MemberProfile> profiles, boolean likedByMe) {
    return new PlatformActivitySummaryResponse(
        activity.getId(),
        activity.getPlatform().getId(),
        activity.getPlatform().getTitle(),
        activity.getImageUrl(),
        activity.getContent(),
        writerName(activity.getUser(), profiles),
        activity.getCreateDate(),
        activity.getLikeCount(),
        activity.getCommentCount(),
        likedByMe);
  }

  private PlatformActivityCommentResponse toComment(
      PlatformActivityComment comment, Map<Long, MemberProfile> profiles) {
    return new PlatformActivityCommentResponse(
        comment.getId(),
        writerName(comment.getUser(), profiles),
        comment.getContent(),
        comment.getCreateDate());
  }

  private Map<Long, MemberProfile> profileMap(Long memberId, MemberProfile profile) {
    return java.util.Collections.singletonMap(memberId, profile);
  }

  private String writerName(Member member, Map<Long, MemberProfile> profiles) {
    MemberProfile profile = profiles.get(member.getId());
    return profile == null ? null : profile.getName();
  }
}
