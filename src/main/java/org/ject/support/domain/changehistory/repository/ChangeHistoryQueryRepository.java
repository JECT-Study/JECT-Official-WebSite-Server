package org.ject.support.domain.changehistory.repository;

import java.util.List;
import org.ject.support.admin.changehistory.dto.ChangeHistorySearchCondition;
import org.ject.support.domain.changehistory.domain.ChangeHistory;

public interface ChangeHistoryQueryRepository {

    List<ChangeHistory> findHistories(ChangeHistorySearchCondition condition, int limit);

    long countHistories(ChangeHistorySearchCondition condition);
}
