package org.ject.support.admin.mail.domain;

import org.ject.support.admin.mail.dto.SearchMailScenarioRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface MailScenarioQueryRepository {

    Page<MailScenario> findScenarios(SearchMailScenarioRequest request,
                                     Pageable pageable);
}
