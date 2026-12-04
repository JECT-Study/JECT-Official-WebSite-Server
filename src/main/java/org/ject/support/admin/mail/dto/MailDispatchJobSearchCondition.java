package org.ject.support.admin.mail.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.ject.support.admin.mail.domain.MailDispatchJobStatus;

public record MailDispatchJobSearchCondition(
        @Schema(description = "모집 공고 ID")
        @Positive Long recruitId,
        @Schema(description = "발송 상태")
        MailDispatchJobStatus status,
        @Schema(description = "이전 페이지의 마지막 발송 작업 ID")
        @Positive Long cursor,
        @Schema(description = "조회 개수", defaultValue = "30")
        @Min(value = 1, message = "조회 개수는 1개 이상이어야 합니다.")
        @Max(value = 100, message = "조회 개수는 100개 이하여야 합니다.")
        Integer size
) {
    public int getSizeOrDefault() {
        return size == null ? 30 : size;
    }
}
