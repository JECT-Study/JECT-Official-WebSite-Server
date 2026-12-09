package org.ject.support.domain.apply.dto;

import java.util.List;

public record PortfolioDeletedEvent(List<String> fileUrls) {

    public PortfolioDeletedEvent {
        fileUrls = List.copyOf(fileUrls);
    }
}
