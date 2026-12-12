package org.ject.support.domain.apply.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class PortfolioDeletionWorkerService {

    private final PortfolioDeletionOutboxService portfolioDeletionOutboxService;

    // 실패했거나 처리되지 않은 포트폴리오 파일 삭제 재시도
    @Scheduled(scheduler = "portfolioScheduler", cron = "0 0 8 * * MON")
    public void retry() {
        try {
            portfolioDeletionOutboxService.retryPortfolioFileDeletions();
        } catch (Exception exception) {
            log.warn("포트폴리오 파일 삭제 재시도 배치 처리 실패 errorType={}", exception.getClass().getSimpleName());
        }
    }
}
