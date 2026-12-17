package io.github.gumitrio.backend.review.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.github.gumitrio.backend.review.domain.Review;

import java.time.LocalDateTime;

/// # 후기 목록의 한 줄
///
/// 댓글 수는 엔티티에 없는 값이라 서비스가 따로 세어서 넘겨줌
public record ReviewSummaryResponse(Long reviewId, String memberName, int rating, String content, long commentCount,
                                    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime createdAt) {
    public static ReviewSummaryResponse of(Review review, long commentCount) {
        return new ReviewSummaryResponse(review.getId(), review.getMember().getName(), review.getRating(), review.getContent(), commentCount, review.getCreatedAt());
    }
}
