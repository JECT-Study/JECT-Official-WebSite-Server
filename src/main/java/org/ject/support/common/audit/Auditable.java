package org.ject.support.common.audit;

public interface Auditable {

    // 변경이력을 조회할 대상 ID 반환
    default String resolveAuditTargetId(String entityId, String contextTargetId) {
        return contextTargetId;
    }
}
