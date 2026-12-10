package org.ject.support.admin.changehistory.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.ject.support.admin.changehistory.dto.ChangeHistoryResponse;
import org.ject.support.admin.changehistory.dto.ChangeHistorySearchCondition;
import org.ject.support.admin.changehistory.service.ChangeHistoryQueryService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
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
    public Page<ChangeHistoryResponse> searchChangeHistories(
        @ModelAttribute @Valid final ChangeHistorySearchCondition condition,
        @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return changeHistoryQueryService.searchChangeHistories(condition, pageable);
    }
}
