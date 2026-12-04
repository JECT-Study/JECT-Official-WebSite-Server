package org.ject.support.admin.mail.repository;

import java.util.List;
import org.ject.support.admin.mail.domain.MailDispatchJob;
import org.ject.support.admin.mail.dto.MailDispatchJobSearchCondition;

public interface MailDispatchJobQueryRepository {

    List<MailDispatchJob> findJobs(Long requestedByAdminId, MailDispatchJobSearchCondition condition, int limit);

    long countJobs(Long requestedByAdminId, MailDispatchJobSearchCondition condition);
}
