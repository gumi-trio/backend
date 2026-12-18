package io.github.gumitrio.backend.review.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.github.gumitrio.backend.review.domain.Review;

import java.time.LocalDateTime;

/// # 후기 상세 응답
///
/// 목록과 달리 상품 ID와 수정 시각이 들어감
public record ReviewResponse(Long reviewId, Long itemId, String memberName, int rating, String content,
                             @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime createdAt,
                             @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime updatedAt) {
    public static ReviewResponse from(Review review) {
        return new ReviewResponse(review.getId(), review.getItem().getId(), review.getMember().getName(), review.getRating(), review.getContent(), review.getCreatedAt(), review.getUpdatedAt());
    }
}
