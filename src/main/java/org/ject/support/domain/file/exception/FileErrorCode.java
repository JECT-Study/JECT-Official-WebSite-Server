package org.ject.support.domain.file.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.ject.support.common.exception.ErrorCode;
import org.springframework.http.HttpStatus;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.PAYLOAD_TOO_LARGE;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

@Getter
@AllArgsConstructor
public enum FileErrorCode implements ErrorCode {
    INVALID_EXTENSION(BAD_REQUEST, "FILE-1", "유효하지 않은 확장자입니다."),
    EXCEEDED_PORTFOLIO_MAX_SIZE(PAYLOAD_TOO_LARGE, "FILE-2", "첨부 가능한 포트폴리오 최대 용량을 초과했습니다."),
    INVALID_FILE_URL(BAD_REQUEST, "FILE-3", "유효하지 않은 파일 URL입니다."),
    FILE_DELETE_FAILURE(SERVICE_UNAVAILABLE, "FILE-4", "파일 삭제에 실패했습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
