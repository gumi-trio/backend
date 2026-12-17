package io.github.gumitrio.backend.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/// # 후기 수정 요청
///
/// 둘 다 선택이고 보낸 값만 바뀜
/// 내용은 `@Pattern`으로 공백만 있는 값을 막음. `@NotBlank`를 쓰면 안 보낸 경우(`null`)까지 막혀서 못 씀
public record ReviewUpdateRequest(@Min(1) @Max(5) Integer rating,
                                  @Size(max = 1000) @Pattern(regexp = "(?s).*\\S.*") String content) {
}
