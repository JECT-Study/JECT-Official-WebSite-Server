package org.ject.support.admin.mail.domain;

import java.util.List;
import org.ject.support.admin.mail.dto.SearchMailScenarioRequest;

public interface MailScenarioQueryRepository {

    List<MailScenario> findScenarios(SearchMailScenarioRequest request, int limit);

    long countScenarios(SearchMailScenarioRequest request);
}
