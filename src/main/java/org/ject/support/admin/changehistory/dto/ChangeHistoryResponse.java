package org.ject.support.admin.changehistory.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import org.ject.support.common.audit.actor.AuditActorType;
import org.ject.support.domain.changehistory.domain.ChangeHistory;

public record ChangeHistoryResponse(
    @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
    Long id,
    @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
    String domain,
    @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED)
    String targetId,
    @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
    String actionType,
    @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
    String changedAt,
    @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
    AuditActorType actorType,
    @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED)
    Long actorId,
    @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED)
    String actorName
) {

    private static final DateTimeFormatter CHANGED_AT_FORMATTER = DateTimeFormatter.ofPattern("yyyy. MM. dd HH:mm:ss");

    public static ChangeHistoryResponse from(final ChangeHistory history, final Map<Long, String> actorEmails) {
        return new ChangeHistoryResponse(
            history.getId(),
            history.getDomain().name(),
            history.getTargetId(),
            history.getActionType().getLabel(),
            formatChangedAt(history.getCreatedAt()),
            history.getActorType(),
            history.getActorId(),
            resolveActorName(history, actorEmails)
        );
    }

    // USER 작업자는 현재 이메일로, SYSTEM 작업자는 actorKey로 표시
    private static String resolveActorName(final ChangeHistory history, final Map<Long, String> actorEmails) {
        if (history.getActorType() == AuditActorType.USER) {
            return history.getActorId() == null ? null : actorEmails.get(history.getActorId());
        }
        return history.getActorKey();
    }

    private static String formatChangedAt(final LocalDateTime createdAt) {
        return createdAt == null ? null : createdAt.format(CHANGED_AT_FORMATTER);
    }
}
