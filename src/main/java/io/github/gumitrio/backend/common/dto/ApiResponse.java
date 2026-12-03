package io.github.gumitrio.backend.common.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.github.gumitrio.backend.common.constants.ErrorCode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * 오류 응답 본문. api-spec.md의 오류 형식을 따른다.
 *
 * <pre>
 * { "status": 409, "code": "NOT_ENOUGH_STOCK", "message": "재고가 부족합니다.", "timestamp": "2026-12-05T14:30:00" }
 * </pre>
 *
 * null인 필드는 JSON에서 빠진다. orderId는 PAYMENT_FAILED(402)일 때만 들어간다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        int status,
        String code,
        String message,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss")
        LocalDateTime timestamp,
        Long orderId,
        T data
) {

    public static ApiResponse<Void> fail(ErrorCode errorCode, String message) {
        return new ApiResponse<>(errorCode.getStatus().value(), errorCode.name(), message, now(), null, null);
    }

    public static ApiResponse<Void> fail(ErrorCode errorCode, String message, Long orderId) {
        return new ApiResponse<>(errorCode.getStatus().value(), errorCode.name(), message, now(), orderId, null);
    }

    private static LocalDateTime now() {
        return LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
    }
}