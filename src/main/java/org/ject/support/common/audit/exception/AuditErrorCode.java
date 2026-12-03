package org.ject.support.common.audit.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.ject.support.common.exception.ErrorCode;
import org.springframework.http.HttpStatus;

import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;

@Getter
@AllArgsConstructor
public enum AuditErrorCode implements ErrorCode {
    AUDIT_ACTOR_RESOLUTION_FAILED(INTERNAL_SERVER_ERROR, "AUDIT-1", "변경이력 작업자를 식별할 수 없습니다."),
    INVALID_AUDIT_ACTOR(INTERNAL_SERVER_ERROR, "AUDIT-2", "변경이력 작업자 정보가 올바르지 않습니다."),
    ;

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
