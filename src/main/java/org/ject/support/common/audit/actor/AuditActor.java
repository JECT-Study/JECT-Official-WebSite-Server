package org.ject.support.common.audit.actor;

import org.ject.support.common.audit.exception.AuditErrorCode;
import org.ject.support.common.audit.exception.AuditException;

// 변경이력에 기록할 사용자 또는 시스템 변경 주체를 표현한다.
public record AuditActor(AuditActorType type, Long actorId, String systemKey) {

    public AuditActor {
        if (type == null) {
            throw new AuditException(AuditErrorCode.INVALID_AUDIT_ACTOR);
        }
        if (type == AuditActorType.USER && (actorId == null || systemKey != null)) {
            throw new AuditException(AuditErrorCode.INVALID_AUDIT_ACTOR);
        }
        if (type == AuditActorType.SYSTEM
            && (systemKey == null || systemKey.isBlank() || systemKey.length() > 100 || actorId != null)) {
            throw new AuditException(AuditErrorCode.INVALID_AUDIT_ACTOR);
        }
    }

    public static AuditActor user(Long actorId) {
        return new AuditActor(AuditActorType.USER, actorId, null);
    }

    public static AuditActor system(String systemKey) {
        return new AuditActor(AuditActorType.SYSTEM, null, systemKey);
    }
}
