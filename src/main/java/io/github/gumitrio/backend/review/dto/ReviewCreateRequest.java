package io.github.gumitrio.backend.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/// # 후기 작성 요청
///
/// 평점(1~5)과 내용(1000자 이하)이 모두 필수임
public record ReviewCreateRequest(@NotNull @Min(1) @Max(5) Integer rating,
                                  @NotBlank @Size(max = 1000) String content) {
}
