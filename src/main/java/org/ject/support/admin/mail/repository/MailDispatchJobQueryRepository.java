package org.ject.support.admin.mail.repository;

import java.util.List;
import org.ject.support.admin.mail.dto.MailDispatchJobSearchCondition;
import org.ject.support.admin.mail.dto.MailDispatchJobResponse;

public interface MailDispatchJobQueryRepository {

    List<Long> findJobs(MailDispatchJobSearchCondition condition, int limit);

    long countJobs(MailDispatchJobSearchCondition condition);

    List<MailDispatchJobResponse> getJobResponses(List<Long> dispatchJobIds);
}
