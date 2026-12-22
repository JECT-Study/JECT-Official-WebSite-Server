package org.ject.support.common.audit;

import org.ject.support.domain.changehistory.domain.ChangeActionType;

import java.util.Optional;

@FunctionalInterface
public interface AuditTargetResolver {

    // 원래 작업 정보와 개별 변경 유형을 기준으로 분류하며, 적용 대상이 아니면 Optional.empty()를 반환한다.
    Optional<AuditTarget> resolve(Auditable entity, AuditContext context, ChangeActionType detailAction);
}
