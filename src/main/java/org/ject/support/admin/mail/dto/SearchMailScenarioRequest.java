package org.ject.support.admin.mail.dto;

import io.swagger.v3.oas.annotations.media.Schema;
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
        Set<MailScenarioType> type
) {
}
