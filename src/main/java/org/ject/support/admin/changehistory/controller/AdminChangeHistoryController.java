package org.ject.support.admin.changehistory.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.ject.support.admin.changehistory.dto.ChangeHistoryResponse;
import org.ject.support.admin.changehistory.dto.ChangeHistorySearchCondition;
import org.ject.support.admin.changehistory.service.ChangeHistoryQueryService;
import org.ject.support.common.response.CursorPageResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/change-histories")
public class AdminChangeHistoryController implements AdminChangeHistoryApiSpec {

    private final ChangeHistoryQueryService changeHistoryQueryService;

    @Override
    @GetMapping
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public CursorPageResponse<ChangeHistoryResponse> searchChangeHistories(
        @ModelAttribute @Valid final ChangeHistorySearchCondition condition) {
        return changeHistoryQueryService.searchChangeHistories(condition);
    }
}
