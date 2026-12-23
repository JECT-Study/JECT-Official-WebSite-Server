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
    DUPLICATE_AUDIT_TARGET_RESOLVER(INTERNAL_SERVER_ERROR, "AUDIT-3", "하나의 변경에 여러 변경이력 분류 규칙이 적용되었습니다."),
    CONFLICTING_AUDIT_TARGET(INTERNAL_SERVER_ERROR, "AUDIT-4", "하나의 엔티티에 여러 변경이력 대상이 지정되었습니다."),
    MISSING_AUDIT_TARGET(INTERNAL_SERVER_ERROR, "AUDIT-5", "변경이력 대상 ID가 등록되지 않았습니다."),
    ;

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
