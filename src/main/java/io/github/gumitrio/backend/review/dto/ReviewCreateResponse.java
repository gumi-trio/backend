package io.github.gumitrio.backend.review.dto;

/// # 후기 작성 응답
///
/// 새로 만든 후기의 ID만 돌려줌
public record ReviewCreateResponse(Long reviewId) {
}
