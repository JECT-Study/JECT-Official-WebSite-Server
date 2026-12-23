package org.ject.support.admin.mail.dto;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record DeleteMailScenariosRequest(
        @ArraySchema(minItems = 1, arraySchema = @Schema(description = "삭제할 메일 템플릿 ID 목록(중복 불가)", example = "[1, 2, 3]"))
        @NotEmpty List<@NotNull Long> scenarioIds
) {
}
