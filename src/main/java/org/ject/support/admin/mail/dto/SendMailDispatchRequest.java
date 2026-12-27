package org.ject.support.admin.mail.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public record SendMailDispatchRequest(
        @NotNull(message = "모집 공고 ID는 필수입니다.")
        @Positive(message = "모집 공고 ID는 양수여야 합니다.")
        Long recruitId,
        @NotNull(message = "시나리오 ID는 필수입니다.")
        @Positive(message = "시나리오 ID는 양수여야 합니다.")
        Long scenarioId,
        @NotEmpty(message = "메일 발송 대상은 비어 있을 수 없습니다.")
        @Size(max = 500, message = "메일 발송 대상은 500명을 초과할 수 없습니다.")
        List<@NotNull(message = "지원 ID는 null일 수 없습니다.") @Positive(message = "지원 ID는 양수여야 합니다.") Long> applyIds,
        @Schema(description = "수정한 제목. 생략 또는 null이면 템플릿 제목 사용", nullable = true)
        @Size(min = 2, max = 50, message = "메일 제목은 변수 치환 전 공백을 포함해 2~50자여야 합니다.")
        @Pattern(regexp = "(?s).*\\S.*", message = "메일 제목은 빈 값일 수 없습니다.")
        String subjectOverride,
        @Schema(description = "수정한 HTML 본문. 생략 또는 null이면 템플릿 본문 사용. 500자 제한 없음", nullable = true)
        @Pattern(regexp = "(?s).*\\S.*", message = "메일 본문은 빈 값일 수 없습니다.")
        String bodyOverride
) {
}
