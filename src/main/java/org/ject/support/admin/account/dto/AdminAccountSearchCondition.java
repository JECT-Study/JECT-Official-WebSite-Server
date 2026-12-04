package org.ject.support.admin.account.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.ject.support.domain.member.MemberStatus;
import org.ject.support.domain.member.Role;

import java.util.List;

public record AdminAccountSearchCondition(
        @Schema(description = "계정 유형(복수 선택)")
        List<Role> roles,
        @Schema(description = "계정 상태(복수 선택)")
        List<MemberStatus> statuses,
        @Schema(description = "이전 페이지의 마지막 관리자 계정 ID")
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
