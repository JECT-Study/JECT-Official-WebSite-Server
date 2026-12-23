package org.ject.support.admin.apply.audit;

import java.util.Optional;
import org.ject.support.common.audit.AuditContext;
import org.ject.support.common.audit.AuditTarget;
import org.ject.support.common.audit.AuditTargetResolver;
import org.ject.support.common.audit.Auditable;
import org.ject.support.domain.applicant.entity.Applicant;
import org.ject.support.domain.apply.domain.Apply;
import org.ject.support.domain.changehistory.domain.ChangeActionType;
import org.ject.support.domain.changehistory.domain.ChangeHistoryDomain;
import org.springframework.stereotype.Component;

@Component
public class ApplyAuditTargetResolver implements AuditTargetResolver {

    @Override
    public Optional<AuditTarget> resolve(Auditable entity, AuditContext context, ChangeActionType detailAction) {
        if (entity instanceof Apply apply) {
            return Optional.of(new AuditTarget(ChangeHistoryDomain.APPLY, detailAction, apply.getId().toString()));
        }
        if (entity instanceof Applicant applicant && context.getDomain() == ChangeHistoryDomain.APPLY) {
            String targetId = context.getTargetId() != null
                    ? context.getTargetId()
                    : context.requireTargetId(Applicant.class, applicant.getId());
            return Optional.of(new AuditTarget(ChangeHistoryDomain.APPLY, context.getAction(), targetId));
        }
        return Optional.empty();
    }
}
