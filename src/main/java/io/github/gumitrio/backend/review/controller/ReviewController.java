package io.github.gumitrio.backend.review.controller;

import io.github.gumitrio.backend.common.dto.PageResponse;
import io.github.gumitrio.backend.common.security.LoginMember;
import io.github.gumitrio.backend.review.dto.ReviewCreateRequest;
import io.github.gumitrio.backend.review.dto.ReviewCreateResponse;
import io.github.gumitrio.backend.review.dto.ReviewResponse;
import io.github.gumitrio.backend.review.dto.ReviewSummaryResponse;
import io.github.gumitrio.backend.review.dto.ReviewUpdateRequest;
import io.github.gumitrio.backend.review.service.ReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

/// # 상품 후기 API
///
/// URL을 `ReviewService` 메서드에 연결만 하고 규칙 검사는 서비스가 함
/// `@LoginMember`가 붙은 메서드만 로그인이 필요하고, 조회 두 개는 누구나 호출할 수 있음
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReviewController {
    private final ReviewService reviewService;

    /// # 후기 작성
    ///
    /// 201과 함께 새 후기의 주소를 `Location` 헤더에 담아 돌려줌
    /// `@Valid`가 평점과 내용을 먼저 검사해서 틀리면 서비스까지 가지 않고 400이 나감
    @PostMapping("/items/{itemId}/reviews")
    public ResponseEntity<ReviewCreateResponse> createReview(@LoginMember Long memberId, @PathVariable Long itemId, @Valid @RequestBody ReviewCreateRequest request) {
        ReviewCreateResponse response = reviewService.createReview(memberId, itemId, request);
        return ResponseEntity.created(URI.create("/api/reviews/" + response.reviewId())).body(response);
    }

    /// # 상품별 후기 목록
    ///
    /// `page`, `size`를 안 보내면 최신순 20개가 기본값임
    @GetMapping("/items/{itemId}/reviews")
    public PageResponse<ReviewSummaryResponse> getReviews(@PathVariable Long itemId, @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return reviewService.findReviews(itemId, pageable);
    }

    /// # 후기 상세
    @GetMapping("/reviews/{reviewId}")
    public ReviewResponse getReview(@PathVariable Long reviewId) {
        return reviewService.findReview(reviewId);
    }

    /// # 후기 수정
    ///
    /// 본문 없이 200만 돌려줌
    @PatchMapping("/reviews/{reviewId}")
    public ResponseEntity<Void> updateReview(@LoginMember Long memberId, @PathVariable Long reviewId, @Valid @RequestBody ReviewUpdateRequest request) {
        reviewService.updateReview(memberId, reviewId, request);
        return ResponseEntity.ok().build();
    }

    /// # 후기 삭제
    ///
    /// 관리자는 남의 후기도 지울 수 있어서 관리자 여부를 서비스에 같이 넘김
    /// 본문 없이 204를 돌려줌
    @DeleteMapping("/reviews/{reviewId}")
    public ResponseEntity<Void> deleteReview(@LoginMember Long memberId, Authentication authentication, @PathVariable Long reviewId) {
        reviewService.deleteReview(memberId, isAdmin(authentication), reviewId);
        return ResponseEntity.noContent().build();
    }

    /// 로그인 정보의 권한 목록에 `ROLE_ADMIN`이 있는지 확인함
    private boolean isAdmin(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }
}
