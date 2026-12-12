package org.ject.support.domain.apply.service;

import org.ject.support.base.UnitTestSupport;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;

class PortfolioDeletionWorkerServiceTest extends UnitTestSupport {

    @InjectMocks
    PortfolioDeletionWorkerService portfolioDeletionWorkerService;

    @Mock
    PortfolioDeletionOutboxService portfolioDeletionOutboxService;

    @Test
    void 포트폴리오_파일_삭제를_재시도한다() {
        // when
        portfolioDeletionWorkerService.retry();

        // then
        verify(portfolioDeletionOutboxService).retryPortfolioFileDeletions();
    }

    @Test
    void 재시도_중_예외가_발생해도_스케줄러로_전파하지_않는다() {
        // given
        willThrow(new RuntimeException()).given(portfolioDeletionOutboxService).retryPortfolioFileDeletions();

        // when, then
        assertThatCode(() -> portfolioDeletionWorkerService.retry()).doesNotThrowAnyException();
    }
}
