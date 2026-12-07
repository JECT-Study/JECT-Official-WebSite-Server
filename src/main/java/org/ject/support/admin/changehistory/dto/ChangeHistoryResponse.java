package org.ject.support.admin.changehistory.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.Map;
import org.ject.support.common.audit.actor.AuditActorType;
import org.ject.support.domain.changehistory.domain.ChangeActionType;
import org.ject.support.domain.changehistory.domain.ChangeHistory;

public record ChangeHistoryResponse(
    @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
    Long id,
    @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
    String domain,
    @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED)
    String targetId,
    @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
    ChangeActionType actionType,
    @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
    LocalDateTime createdAt,
    @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
    AuditActorType actorType,
    @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED)
    Long actorId,
    @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED)
    String actorEmail,
    @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED)
    String actorKey
) {

    public static ChangeHistoryResponse from(final ChangeHistory history, final Map<Long, String> actorEmails) {
        return new ChangeHistoryResponse(
            history.getId(),
            history.getDomain(),
            history.getTargetId(),
            history.getActionType(),
            history.getCreatedAt(),
            history.getActorType(),
            history.getActorId(),
            resolveActorEmail(history, actorEmails),
            history.getActorKey()
        );
    }

    // USER 작업자는 현재 이메일로, SYSTEM 작업자는 actorKey로 표시
    private static String resolveActorEmail(final ChangeHistory history, final Map<Long, String> actorEmails) {
        if (history.getActorType() != AuditActorType.USER || history.getActorId() == null) {
            return null;
        }
        return actorEmails.get(history.getActorId());
    }
}
