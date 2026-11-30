package org.ject.support.common.audit;

import lombok.Getter;
import org.ject.support.common.audit.actor.AuditActor;
import org.ject.support.domain.changehistory.domain.ChangeActionType;
import org.ject.support.domain.changehistory.domain.ChangeDetail;

import java.util.ArrayList;
import java.util.List;

@Getter
public class AuditContext {

    private final String domain;
    private final ChangeActionType action;
    private final String targetId;
    private final AuditActor actor;
    private final List<ChangeDetail> details = new ArrayList<>();

    public AuditContext(String domain, ChangeActionType action, String targetId, AuditActor actor) {
        this.domain = domain;
        this.action = action;
        this.targetId = targetId;
        this.actor = actor;
    }

    public void addDetail(ChangeDetail changeDetail) {
        this.details.add(changeDetail);
    }
}
