package org.ject.support.admin.apply.audit;

import java.util.List;
import org.ject.support.common.audit.AuditContext;
import org.ject.support.common.audit.AuditContextHolder;
import org.ject.support.domain.applicant.entity.Applicant;
import org.ject.support.domain.apply.domain.Apply;

public final class ApplyAuditMapper {

    private ApplyAuditMapper() {
    }

    public static void register(List<Apply> applies) {
        AuditContext context = AuditContextHolder.get();
        if (context == null) {
            return;
        }
        for (Apply apply : applies) {
            context.registerTargetId(Applicant.class, apply.getApplicant().getId(), apply.getId().toString());
        }
    }
}
