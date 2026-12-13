package org.ject.support.common.audit;

import lombok.Getter;
import org.ject.support.common.audit.actor.AuditActor;
import org.ject.support.domain.changehistory.domain.ChangeActionType;
import org.ject.support.domain.changehistory.domain.ChangeDetail;
import org.ject.support.domain.changehistory.domain.ChangeHistoryDomain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
public class AuditContext {

    private final ChangeHistoryDomain domain;
    private final ChangeActionType action;
    private final String targetId;
    private final AuditActor actor;
    private final List<ChangeDetail> details = new ArrayList<>();
    private final Map<String, List<ChangeDetail>> detailsByTargetId = new LinkedHashMap<>();

    public AuditContext(ChangeHistoryDomain domain, ChangeActionType action, String targetId, AuditActor actor) {
        this.domain = domain;
        this.action = action;
        this.targetId = targetId;
        this.actor = actor;
    }

    public void addDetail(ChangeDetail changeDetail) {
        addDetail(targetId, changeDetail);
    }

    public void addDetail(String targetId, ChangeDetail changeDetail) {
        this.details.add(changeDetail);
        this.detailsByTargetId.computeIfAbsent(targetId, ignored -> new ArrayList<>()).add(changeDetail);
    }

}
