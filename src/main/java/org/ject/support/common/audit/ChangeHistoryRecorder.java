package org.ject.support.common.audit;

import java.util.List;
import java.util.Map;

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
        if (context.getDetailsByTargetId().isEmpty()) {
            return;
        }

        for (Map.Entry<String, List<ChangeDetail>> entry : context.getDetailsByTargetId().entrySet()) {
            ChangeHistory changeHistory = ChangeHistory.create(
                context.getDomain(),
                context.getAction(),
                entry.getKey(),
                context.getActor(),
                entry.getValue()
            );
            changeHistoryRepository.save(changeHistory);
        }
    }
}
