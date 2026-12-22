package org.ject.support.common.audit;

import org.ject.support.domain.changehistory.domain.ChangeActionType;
import org.ject.support.domain.changehistory.domain.ChangeHistoryDomain;

// 하나의 변경이력으로 묶을 기준
public record AuditTarget(ChangeHistoryDomain domain, ChangeActionType action, String targetId) {
}
