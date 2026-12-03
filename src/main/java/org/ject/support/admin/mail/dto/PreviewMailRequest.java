package org.ject.support.admin.mail.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * 메일 미리보기 요청 DTO입니다.
 */
public record PreviewMailRequest(
        @NotNull(message = "시나리오 ID는 필수입니다.")
        @Positive(message = "시나리오 ID는 양수여야 합니다.")
        Long scenarioId,
        @NotNull(message = "지원 ID는 필수입니다.")
        @Positive(message = "지원 ID는 양수여야 합니다.")
        Long applyId
) {
}
