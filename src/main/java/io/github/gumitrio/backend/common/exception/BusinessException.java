package io.github.gumitrio.backend.common.exception;

import io.github.gumitrio.backend.common.constants.ErrorCode;
import lombok.Getter;

/**
 * 비즈니스 규칙 위반을 나타내는 공통 예외. 서비스 계층에서
 * {@code throw new BusinessException(ErrorCode.ITEM_NOT_FOUND)}처럼 던지면
 * GlobalExceptionHandler가 ErrorCode의 상태 코드와 형식으로 응답한다.
 * 도메인별 예외(예: NotEnoughStockException)는 이 클래스를 상속해 만든다.
 */
@Getter
public class BusinessException extends RuntimeException {
    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getDescription());
        this.errorCode = errorCode;
    }

    /** 기본 메시지 대신 상황에 맞는 메시지를 응답에 담을 때 쓴다. */
    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }
}