package org.ject.support.admin.mail.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.ject.support.admin.mail.domain.MailScenarioCategory;
import org.ject.support.admin.mail.domain.MailScenarioType;

/**
 * 메일 시나리오 생성/수정 요청 DTO입니다.
 */
public record MailScenarioRequest(
        @NotBlank(message = "시나리오 이름은 필수입니다.")
        String name,
        @NotNull(message = "시나리오 카테고리는 필수입니다.")
        MailScenarioCategory category,
        @NotNull(message = "시나리오 타입은 필수입니다.")
        MailScenarioType type,
        @NotBlank(message = "메일 제목 템플릿은 필수입니다.")
        String subjectTemplate,
        @NotBlank(message = "메일 본문 템플릿은 필수입니다.")
        String bodyTemplate,
        @NotNull(message = "활성화 여부는 필수입니다.")
        Boolean active
) {
}
