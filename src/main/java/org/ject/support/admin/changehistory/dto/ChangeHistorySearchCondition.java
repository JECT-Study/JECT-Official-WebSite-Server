package org.ject.support.admin.changehistory.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.ject.support.domain.changehistory.domain.ChangeHistoryDomain;

public record ChangeHistorySearchCondition(
    @Schema(description = "변경이력 도메인", example = "MEMBER", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "도메인을 입력해주세요.")
    ChangeHistoryDomain domain,

    @Schema(description = "변경 대상 ID (미지정 시 도메인 전체 이력 조회)", example = "563")
    @Size(max = 100, message = "대상 ID는 100자 이하여야 합니다.")
    @Pattern(regexp = "(?U).*\\S.*", message = "대상 ID는 공백일 수 없습니다.")
    String targetId
) {
}
