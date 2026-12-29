package org.ject.support.admin.mail.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDateTime;
import org.ject.support.admin.mail.domain.MailDispatchJob;
import org.ject.support.admin.mail.domain.MailDispatchJobStatus;
import org.ject.support.domain.apply.domain.SelectionResult;
import org.ject.support.domain.recruit.domain.RecruitType;

public record MailDispatchJobResponse(
        @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
        Long dispatchJobId,
        @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
        Long scenarioId,
        @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
        Long recruitId,
        @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
        Long requestedByAdminId,
        @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
        MailDispatchJobStatus status,
        @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
        int targetCount,
        @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
        int processingCount,
        @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
        int successCount,
        @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
        int failedCount,
        @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
        int unknownCount,
        @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
        LocalDateTime requestedAt,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED)
        LocalDateTime startedAt,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED)
        LocalDateTime finishedAt,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED)
        Instant scheduledAt,
        @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
        int excludedCount,
        @Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED, description = "대표 수신자의 발송 제목. 과거 이력은 저장된 제목 원문 사용")
        String subject,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED, description = "첫 번째 발송 대상의 현재 이름")
        String representativeRecipientName,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED, description = "수신 대상 모집유형")
        RecruitType recruitType,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED, description = "예약 당시 선정 결과. 결과가 없거나 혼합된 경우 null")
        SelectionResult selectionResult,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED, description = "등록자의 현재 이름")
        String requestedByAdminName
) {

    public MailDispatchJobResponse(Long dispatchJobId, Long scenarioId, Long recruitId, Long requestedByAdminId,
                                   MailDispatchJobStatus status, int targetCount, int processingCount,
                                   int successCount, int failedCount, int unknownCount,
                                   LocalDateTime requestedAt, LocalDateTime startedAt, LocalDateTime finishedAt,
                                   Instant scheduledAt) {
        this(dispatchJobId, scenarioId, recruitId, requestedByAdminId, status, targetCount, processingCount,
                successCount, failedCount, unknownCount, requestedAt, startedAt, finishedAt, scheduledAt, 0, null, null, null, null, null);
    }

    public static MailDispatchJobResponse from(MailDispatchJob job) {
        return of(job, job.getSubjectTemplate(), null, null, null, null);
    }

    public static MailDispatchJobResponse of(MailDispatchJob job, String subject, String representativeRecipientName,
                                             RecruitType recruitType, SelectionResult selectionResult,
                                             String requestedByAdminName) {
        return new MailDispatchJobResponse(
                job.getId(),
                job.getScenarioId(),
                job.getRecruitId(),
                job.getRequestedByAdminId(),
                job.getStatus(),
                job.getTargetCount(),
                job.getProcessingCount(),
                job.getSuccessCount(),
                job.getFailedCount(),
                job.getUnknownCount(),
                job.getRequestedAt(),
                job.getStartedAt(),
                job.getFinishedAt(),
                job.getScheduledAt(),
                job.getExcludedCount(),
                subject,
                representativeRecipientName,
                recruitType,
                selectionResult,
                requestedByAdminName
        );
    }
}
