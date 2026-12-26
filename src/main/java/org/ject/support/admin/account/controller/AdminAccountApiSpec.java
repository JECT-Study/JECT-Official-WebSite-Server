package org.ject.support.admin.account.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.ject.support.admin.account.dto.AdminAccountActiveUpdateRequest;
import org.ject.support.admin.account.dto.AdminAccountBulkDeactivateRequest;
import org.ject.support.admin.account.dto.AdminAccountCreateRequest;
import org.ject.support.admin.account.dto.AdminAccountResponse;
import org.ject.support.admin.account.dto.AdminAccountRoleUpdateRequest;
import org.ject.support.admin.account.dto.AdminAccountSearchCondition;
import org.ject.support.admin.account.dto.AdminAccountUpdateRequest;
import org.ject.support.common.response.CursorPageResponse;
import org.ject.support.common.security.AuthPrincipal;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

@Tag(name = "Admin Account", description = "관리자 계정 관리 API")
public interface AdminAccountApiSpec {

    @Operation(
            summary = "관리자 계정 목록 조회",
            description = "관리자 계정 목록을 조회합니다. 계정 유형과 상태를 복수 필터로 선택할 수 있습니다.")
    CursorPageResponse<AdminAccountResponse> findAccounts(
            @ParameterObject @ModelAttribute @Valid AdminAccountSearchCondition condition);

    @Operation(
            summary = "관리자 계정 상세 조회",
            description = "관리자 계정 한 건의 정보를 조회합니다. 비활성화된 계정도 조회할 수 있습니다.")
    AdminAccountResponse findAccount(@PathVariable Long memberId);

    @Operation(
            summary = "관리자 계정 생성",
            description = "관리자 계정 유형의 계정을 생성합니다.")
    void createAccount(@RequestBody @Valid AdminAccountCreateRequest request);

    @Operation(
            summary = "관리자 계정 정보 수정",
            description = "관리자 계정의 이메일, 이름, 권한, 활성화 상태를 수정합니다.")
    void updateAccount(@AuthPrincipal Long requesterId,
            @PathVariable Long memberId,
            @RequestBody @Valid AdminAccountUpdateRequest request);

    @Operation(
            summary = "관리자 계정 권한 수정",
            description = "관리자 계정의 권한을 수정합니다.")
    void updateRole(@PathVariable Long memberId,
            @RequestBody @Valid AdminAccountRoleUpdateRequest request);

    @Operation(
            summary = "관리자 계정 일괄 비활성화",
            description = "요청한 관리자 계정을 일괄 비활성화합니다. 활성화는 단건 API를 사용합니다.")
    void deactivateAccounts(@AuthPrincipal Long requesterId,
                 @RequestBody @Valid @NotEmpty List<@NotNull @Valid AdminAccountBulkDeactivateRequest> requests);

    @Operation(
            summary = "관리자 계정 활성화 상태 수정",
            description = "관리자 계정을 활성화하거나 비활성화합니다.")
    void updateActive(@AuthPrincipal Long requesterId,
            @PathVariable Long memberId,
              @RequestBody @Valid AdminAccountActiveUpdateRequest request);
}
