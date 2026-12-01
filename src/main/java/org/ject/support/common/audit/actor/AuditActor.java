package org.ject.support.common.audit.actor;

import java.util.Objects;

// 변경이력에 기록할 사용자 또는 시스템 변경 주체를 표현한다.
public record AuditActor(AuditActorType type, Long actorId, String systemKey) {

    public AuditActor {
        Objects.requireNonNull(type, "type");
        if (type == AuditActorType.USER && (actorId == null || systemKey != null)) {
            throw new IllegalArgumentException("USER 작업자는 actorId만 가져야 합니다.");
        }
        if (type == AuditActorType.SYSTEM
            && (systemKey == null || systemKey.isBlank() || systemKey.length() > 100 || actorId != null)) {
            throw new IllegalArgumentException("SYSTEM 작업자 정보가 올바르지 않습니다.");
        }
    }

    public static AuditActor user(Long actorId) {
        return new AuditActor(AuditActorType.USER, actorId, null);
    }

    public static AuditActor system(String systemKey) {
        return new AuditActor(AuditActorType.SYSTEM, null, systemKey);
    }
}
