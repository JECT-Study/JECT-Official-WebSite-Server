package org.ject.support.admin.member.dto.request;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

@Schema(description = "구성원 일괄 삭제 요청")
public record DeleteMembersRequest(
	@Schema(description = "삭제할 구성원 활동 ID 목록(중복 불가)", example = "[1, 2, 3]")
	@NotEmpty List<@NotNull Long> memberActivityIds
) {
}
