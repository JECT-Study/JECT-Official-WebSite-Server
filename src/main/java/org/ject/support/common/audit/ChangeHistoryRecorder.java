package org.ject.support.common.audit;

import lombok.RequiredArgsConstructor;
import org.ject.support.domain.changehistory.domain.ChangeDetail;
import org.ject.support.domain.changehistory.domain.ChangeHistory;
import org.ject.support.domain.changehistory.repository.ChangeHistoryRepository;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ChangeHistoryRecorder {

    private final ChangeHistoryRepository changeHistoryRepository;

    public void record(AuditContext context) {
        context.getDetailsByTarget().forEach((target, details) -> {
            ChangeHistory changeHistory = ChangeHistory.create(
                target.domain(),
                target.action(),
                target.targetId(),
                context.getActor(),
                details
            );
            changeHistoryRepository.save(changeHistory);
        });
    }
}
