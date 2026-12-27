package org.ject.support.common.audit;

import lombok.AccessLevel;
import lombok.Getter;
import org.ject.support.common.audit.actor.AuditActor;
import org.ject.support.common.audit.exception.AuditErrorCode;
import org.ject.support.common.audit.exception.AuditException;
import org.ject.support.domain.changehistory.domain.ChangeActionType;
import org.ject.support.domain.changehistory.domain.ChangeDetail;
import org.ject.support.domain.changehistory.domain.ChangeHistoryDomain;

import java.util.ArrayList;
import java.util.HashMap;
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
    private final List<AuditTargetResolver> targetResolvers;
    private final Map<AuditTarget, List<ChangeDetail>> detailsByTarget = new LinkedHashMap<>();

    @Getter(AccessLevel.NONE)
    private final Map<EntityKey, String> targetIds = new HashMap<>();

    private record EntityKey(Class<? extends Auditable> type, Long id) {}

    public AuditContext(ChangeHistoryDomain domain, ChangeActionType action, String targetId, AuditActor actor) {
        this(domain, action, targetId, actor, List.of());
    }

    public AuditContext(ChangeHistoryDomain domain, ChangeActionType action, String targetId, AuditActor actor,
                        List<AuditTargetResolver> targetResolvers) {
        this.targetResolvers = targetResolvers;
        this.domain = domain;
        this.action = action;
        this.targetId = targetId;
        this.actor = actor;
    }

    public void registerTargetId(Class<? extends Auditable> type, Long entityId, String targetId) {
        String existing = targetIds.putIfAbsent(new EntityKey(type, entityId), targetId);
        if (existing != null && !existing.equals(targetId)) {
            throw new AuditException(AuditErrorCode.CONFLICTING_AUDIT_TARGET);
        }
    }

    public String requireTargetId(Class<? extends Auditable> type, Long entityId) {
        String mappedId = targetIds.get(new EntityKey(type, entityId));
        if (mappedId == null) {
            throw new AuditException(AuditErrorCode.MISSING_AUDIT_TARGET);
        }
        return mappedId;
    }

    public void addDetail(ChangeDetail changeDetail) {
        addDetail(targetId, changeDetail);
    }

    public void addDetail(String targetId, ChangeDetail changeDetail) {
        collect(new AuditTarget(domain, action, targetId), changeDetail);
    }

    public void collectChange(Auditable entity, ChangeDetail detail) {
        AuditTarget target = null;
        for (AuditTargetResolver resolver : targetResolvers) {
            var resolved = resolver.resolve(entity, this, detail.getActionType());
            if (resolved.isEmpty()) {
                continue;
            }
            if (target != null) {
                throw new AuditException(AuditErrorCode.DUPLICATE_AUDIT_TARGET_RESOLVER);
            }
            target = resolved.get();
        }
        if (target == null) {
            addDetail(entity.resolveAuditTargetId(detail.getEntityId(), targetId), detail);
            return;
        }
        collect(target, detail);
    }

    private void collect(AuditTarget target, ChangeDetail detail) {
        details.add(detail);
        detailsByTarget.computeIfAbsent(target, ignored -> new ArrayList<>()).add(detail);
    }

}
