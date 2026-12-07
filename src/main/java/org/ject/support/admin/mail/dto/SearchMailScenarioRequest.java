package org.ject.support.admin.mail.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.Set;
import org.ject.support.admin.mail.domain.MailScenarioCategory;
import org.ject.support.admin.mail.domain.MailScenarioType;

public record SearchMailScenarioRequest(
        @Schema(description = "구분(복수 선택)")
        @Size(min = 1)
        Set<MailScenarioCategory> category,
        @Schema(description = "타입(복수 선택)")
        @Size(min = 1)
        Set<MailScenarioType> type,
        @Schema(description = "이전 페이지의 마지막 메일 템플릿 ID")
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
