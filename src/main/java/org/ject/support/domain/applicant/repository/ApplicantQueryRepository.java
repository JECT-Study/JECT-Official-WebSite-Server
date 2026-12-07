package org.ject.support.domain.applicant.repository;

import org.ject.support.admin.account.dto.AdminAccountSearchCondition;
import org.ject.support.domain.applicant.dto.ApplicantAccountProjection;

import java.util.List;

public interface ApplicantQueryRepository {

    List<String> findEmailsByIdsAndNotSubmitted(List<Long> applicantIds);

    List<ApplicantAccountProjection> findAccounts(AdminAccountSearchCondition condition, int limit);

    long countAccounts(AdminAccountSearchCondition condition);
}
