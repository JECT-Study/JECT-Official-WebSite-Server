package org.ject.support.admin.changehistory.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.ject.support.admin.changehistory.dto.ChangeHistoryResponse;
import org.ject.support.admin.changehistory.dto.ChangeHistorySearchCondition;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.ModelAttribute;

@Tag(name = "Admin Change History", description = "관리자 변경이력 조회 API")
public interface AdminChangeHistoryApiSpec {

    @Operation(
        summary = "변경이력 목록 조회",
        description = "도메인으로 변경이력을 최신순으로 조회합니다. 대상 ID를 지정하면 해당 대상의 이력만 조회합니다.")
    Page<ChangeHistoryResponse> searchChangeHistories(
        @ParameterObject @ModelAttribute @Valid ChangeHistorySearchCondition condition,
        Pageable pageable);
}
