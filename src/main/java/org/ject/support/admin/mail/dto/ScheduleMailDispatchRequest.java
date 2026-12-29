package org.ject.support.admin.mail.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.List;

public record ScheduleMailDispatchRequest(
        @NotNull @Positive Long recruitId,
        @NotNull @Positive Long scenarioId,
        @NotEmpty @Size(max = 500) List<@NotNull @Positive Long> applyIds,
        @Schema(description = "수정한 제목. 생략 또는 null이면 템플릿 제목 사용", nullable = true)
        @Size(min = 2, max = 50, message = "메일 제목은 변수 치환 전 공백을 포함해 2~50자여야 합니다.")
        @Pattern(regexp = "(?s).*\\S.*", message = "메일 제목은 빈 값일 수 없습니다.")
        String subjectOverride,
        @Schema(description = "수정한 HTML 본문. 생략 또는 null이면 템플릿 본문 사용. 500자 제한 없음", nullable = true)
        @Pattern(regexp = "(?s).*\\S.*", message = "메일 본문은 빈 값일 수 없습니다.")
        String bodyOverride,
        @NotNull
        @Schema(description = "시간대가 포함된 예약 시각. 한국 시간은 +09:00으로 입력",
                example = "2026-10-07T10:00:00+09:00")
        OffsetDateTime scheduledAt
) {
}
