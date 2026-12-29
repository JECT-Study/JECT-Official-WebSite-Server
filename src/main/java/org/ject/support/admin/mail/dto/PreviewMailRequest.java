package org.ject.support.admin.mail.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 메일 미리보기 요청 DTO입니다.
 */
public record PreviewMailRequest(
        @NotNull(message = "시나리오 ID는 필수입니다.")
        @Positive(message = "시나리오 ID는 양수여야 합니다.")
        Long scenarioId,
        @NotNull(message = "지원 ID는 필수입니다.")
        @Positive(message = "지원 ID는 양수여야 합니다.")
        Long applyId,
        @Schema(description = "수정한 제목. 생략 또는 null이면 템플릿 제목 사용", nullable = true)
        @Size(min = 2, max = 50, message = "메일 제목은 변수 치환 전 공백을 포함해 2~50자여야 합니다.")
        @Pattern(regexp = "(?s).*\\S.*", message = "메일 제목은 빈 값일 수 없습니다.")
        String subjectOverride,
        @Schema(description = "수정한 HTML 본문. 생략 또는 null이면 템플릿 본문 사용. 500자 제한 없음", nullable = true)
        @Pattern(regexp = "(?s).*\\S.*", message = "메일 본문은 빈 값일 수 없습니다.")
        String bodyOverride
) {
}
