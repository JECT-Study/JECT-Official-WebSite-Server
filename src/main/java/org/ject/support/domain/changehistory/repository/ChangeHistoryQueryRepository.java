package org.ject.support.domain.changehistory.repository;

import org.ject.support.admin.changehistory.dto.ChangeHistorySearchCondition;
import org.ject.support.domain.changehistory.domain.ChangeHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ChangeHistoryQueryRepository {

    Page<ChangeHistory> findHistories(ChangeHistorySearchCondition condition, Pageable pageable);
}
