package org.ject.support.domain.apply.service;

import lombok.RequiredArgsConstructor;
import org.ject.support.domain.apply.dto.PortfolioDeletedEvent;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
@RequiredArgsConstructor
public class PortfolioDeletedEventHandler {

    private final PortfolioDeletionOutboxService portfolioDeletionOutboxService;

    // DB 커밋 후 별도 스레드에서 S3 삭제와 결과 기록
    @Async("portfolioScheduler")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handlePortfolioDeleted(PortfolioDeletedEvent event) {
        portfolioDeletionOutboxService.deletePortfolioFiles(event.fileUrls());
    }
}
