package org.ject.support.domain.apply.service;

import org.ject.support.base.UnitTestSupport;
import org.ject.support.domain.apply.dto.PortfolioDeletedEvent;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import java.util.List;

import static org.mockito.Mockito.verify;

class PortfolioDeletedEventHandlerTest extends UnitTestSupport {

    @InjectMocks
    PortfolioDeletedEventHandler portfolioDeletedEventHandler;

    @Mock
    PortfolioDeletionOutboxService portfolioDeletionOutboxService;

    @Test
    void 포트폴리오가_삭제되면_삭제된_파일을_S3에서_삭제한다() {
        // when
        portfolioDeletedEventHandler.handlePortfolioDeleted(new PortfolioDeletedEvent(List.of("a.pdf", "b.pdf")));

        // then
        verify(portfolioDeletionOutboxService).deletePortfolioFiles(List.of("a.pdf", "b.pdf"));
    }
}
