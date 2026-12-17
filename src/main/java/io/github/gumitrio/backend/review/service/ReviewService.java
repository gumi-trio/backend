package io.github.gumitrio.backend.review.service;

import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.dto.PageResponse;
import io.github.gumitrio.backend.common.exception.BusinessException;
import io.github.gumitrio.backend.item.domain.Item;
import io.github.gumitrio.backend.item.repository.ItemRepository;
import io.github.gumitrio.backend.member.domain.Member;
import io.github.gumitrio.backend.member.repository.MemberRepository;
import io.github.gumitrio.backend.review.domain.Review;
import io.github.gumitrio.backend.review.dto.ReviewCreateRequest;
import io.github.gumitrio.backend.review.dto.ReviewCreateResponse;
import io.github.gumitrio.backend.review.dto.ReviewResponse;
import io.github.gumitrio.backend.review.dto.ReviewSummaryResponse;
import io.github.gumitrio.backend.review.dto.ReviewUpdateRequest;
import io.github.gumitrio.backend.review.repository.ReviewCommentRepository;
import io.github.gumitrio.backend.review.repository.ReviewCommentRepository.CommentCount;
import io.github.gumitrio.backend.review.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/// # 상품 후기 서비스
///
/// 조회는 누구나, 작성은 그 상품을 주문한 회원만 가능함
/// 수정은 작성자만, 삭제는 작성자와 관리자가 가능함
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final ReviewCommentRepository reviewCommentRepository;
    private final ItemRepository itemRepository;
    private final MemberRepository memberRepository;

    /// # 후기 작성
    ///
    /// 주문한 상품에만, 상품당 한 번만 쓸 수 있음
    ///
    /// ## 검사 순서
    ///
    /// 하나라도 걸리면 저장하지 않음
    ///
    /// 1. 상품이 없으면 404 `ITEM_NOT_FOUND`
    /// 2. ORDER 상태 주문이 없으면 403 `REVIEW_NOT_ALLOWED` (전부 취소한 경우 포함)
    /// 3. 이미 쓴 후기가 있으면 409 `DUPLICATE_REVIEW`
    @Transactional
    public ReviewCreateResponse createReview(Long memberId, Long itemId, ReviewCreateRequest request) {
        Member member = memberRepository.findById(memberId).orElseThrow(() -> new BusinessException(ErrorCode.INVALID_TOKEN));
        Item item = itemRepository.findById(itemId).orElseThrow(() -> new BusinessException(ErrorCode.ITEM_NOT_FOUND));

        if (!reviewRepository.existsOrderedItem(memberId, itemId)) throw new BusinessException(ErrorCode.REVIEW_NOT_ALLOWED);
        if (reviewRepository.existsByMemberIdAndItemId(memberId, itemId)) throw new BusinessException(ErrorCode.DUPLICATE_REVIEW);

        try {
            Review review = reviewRepository.saveAndFlush(new Review(member, item, request.rating(), request.content()));
            return new ReviewCreateResponse(review.getId());
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.DUPLICATE_REVIEW); // 동시 요청이 중복 검사를 둘 다 통과하면 유니크 제약에 걸림
        }
    }

    /// # 상품별 후기 목록
    ///
    /// 없는 상품이면 404 `ITEM_NOT_FOUND`
    ///
    /// ## 댓글 수
    ///
    /// 댓글 수를 후기마다 따로 세면 후기 개수만큼 쿼리가 나가서,
    /// 한 페이지 분량을 쿼리 한 번으로 모은 뒤 붙임. 댓글이 없는 후기는 0으로 채움
    public PageResponse<ReviewSummaryResponse> findReviews(Long itemId, Pageable pageable) {
        if (!itemRepository.existsById(itemId)) throw new BusinessException(ErrorCode.ITEM_NOT_FOUND);

        Page<Review> reviews = reviewRepository.findByItemId(itemId, pageable);
        List<Long> reviewIds = reviews.getContent().stream().map(Review::getId).toList();
        Map<Long, Long> commentCounts = reviewCommentRepository.countByReviewIds(reviewIds).stream()
                .collect(Collectors.toMap(CommentCount::getReviewId, CommentCount::getCommentCount));

        return PageResponse.from(reviews.map(review -> ReviewSummaryResponse.of(review, commentCounts.getOrDefault(review.getId(), 0L))));
    }

    /// # 후기 상세
    ///
    /// 없으면 404 `REVIEW_NOT_FOUND`
    public ReviewResponse findReview(Long reviewId) {
        return ReviewResponse.from(getReview(reviewId));
    }

    /// # 후기 수정
    ///
    /// 작성자만 가능하고 관리자도 남의 후기는 못 고침
    ///
    /// 요청에 담긴 필드만 바꾸고 `null`로 온 필드는 그대로 둠
    /// 작성자가 아니면 403 `ACCESS_DENIED`
    @Transactional
    public void updateReview(Long memberId, Long reviewId, ReviewUpdateRequest request) {
        Review review = getReview(reviewId);
        if (!review.getMember().getId().equals(memberId)) throw new BusinessException(ErrorCode.ACCESS_DENIED);

        review.update(request.rating(), request.content());
    }

    /// # 후기 삭제
    ///
    /// 작성자와 관리자가 가능함
    ///
    /// 둘 다 아니면 403 `ACCESS_DENIED`
    @Transactional
    public void deleteReview(Long memberId, boolean isAdmin, Long reviewId) {
        Review review = getReview(reviewId);
        if (!isAdmin && !review.getMember().getId().equals(memberId)) throw new BusinessException(ErrorCode.ACCESS_DENIED);

        reviewRepository.delete(review); // 댓글을 따로 안 지워도 review_comment FK의 ON DELETE CASCADE로 같이 지워짐
    }

    private Review getReview(Long reviewId) {
        return reviewRepository.findById(reviewId).orElseThrow(() -> new BusinessException(ErrorCode.REVIEW_NOT_FOUND));
    }
}
