package org.ject.support.admin.mail.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jsoup.Jsoup;
import org.ject.support.admin.mail.domain.MailScenarioCategory;
import org.ject.support.admin.mail.domain.MailScenarioType;

/**
 * 메일 시나리오 생성/수정 요청 DTO입니다.
 */
public record MailScenarioRequest(
        @NotBlank(message = "시나리오 이름은 필수입니다.")
        @Size(min = 2, max = 30, message = "템플릿명은 공백을 포함해 2~30자여야 합니다.")
        String name,
        @NotNull(message = "시나리오 카테고리는 필수입니다.")
        MailScenarioCategory category,
        @NotNull(message = "시나리오 타입은 필수입니다.")
        MailScenarioType type,
        @NotBlank(message = "메일 제목 템플릿은 필수입니다.")
        @Size(min = 2, max = 40, message = "메일 제목은 변수 치환 전 공백을 포함해 2~40자여야 합니다.")
        String subjectTemplate,
        @Schema(description = "변수 치환 전 HTML 서식을 제외하고 공백 포함 500자 이하")
        @NotBlank(message = "메일 본문 템플릿은 필수입니다.")
        String bodyTemplate,
        @NotNull(message = "활성화 여부는 필수입니다.")
        Boolean active
) {

    // HTML 서식을 제외하고 공백을 보존한 본문 길이 검증
    @JsonIgnore
    @AssertTrue(message = "메일 본문은 HTML 서식을 제외하고 공백을 포함해 500자 이하여야 합니다.")
    public boolean isValidBodyLength() {
        return bodyTemplate == null || Jsoup.parseBodyFragment(bodyTemplate).body().wholeText().length() <= 500;
    }
}
