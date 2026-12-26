package org.ject.support.admin.account.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.ject.support.admin.account.dto.AdminAccountResponse;
import org.ject.support.admin.account.dto.AdminAccountActiveUpdateRequest;
import org.ject.support.admin.account.dto.AdminAccountBulkDeactivateRequest;
import org.ject.support.admin.account.dto.AdminAccountCreateRequest;
import org.ject.support.admin.account.dto.AdminAccountRoleUpdateRequest;
import org.ject.support.admin.account.dto.AdminAccountUpdateRequest;
import org.ject.support.admin.account.dto.AdminAccountSearchCondition;
import org.ject.support.admin.account.service.AdminAccountService;
import org.ject.support.common.response.CursorPageResponse;
import org.ject.support.common.security.AuthPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/accounts")
public class AdminAccountController implements AdminAccountApiSpec {

    private final AdminAccountService adminAccountService;

    @Override
    @GetMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_OPERATIONS', 'ROLE_SUPPORTER')")
    public CursorPageResponse<AdminAccountResponse> findAccounts(
            @ModelAttribute @Valid final AdminAccountSearchCondition condition) {
        return adminAccountService.findAccounts(condition);
    }

    @Override
    @GetMapping("/{memberId}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_OPERATIONS', 'ROLE_SUPPORTER')")
    public AdminAccountResponse findAccount(@PathVariable final Long memberId) {
        return adminAccountService.findAccount(memberId);
    }

    @Override
    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public void createAccount(@RequestBody @Valid final AdminAccountCreateRequest request) {
        adminAccountService.createAccount(request);
    }

    @Override
    @PatchMapping("/{memberId}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public void updateAccount(@AuthPrincipal final Long requesterId,
                              @PathVariable final Long memberId,
                              @RequestBody @Valid final AdminAccountUpdateRequest request) {
        adminAccountService.updateAccount(requesterId, memberId, request);
    }

    @Override
    @PatchMapping("/{memberId}/role")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public void updateRole(@PathVariable final Long memberId,
                           @RequestBody @Valid final AdminAccountRoleUpdateRequest request) {
        adminAccountService.updateRole(memberId, request);
    }

    @Override
    @PatchMapping("/members/active")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public void deactivateAccounts(@AuthPrincipal final Long requesterId,
                                   @RequestBody @Valid @NotEmpty final List<@NotNull @Valid AdminAccountBulkDeactivateRequest> requests) {
        adminAccountService.deactivateAccounts(requesterId, requests);
    }

    @Override
    @PatchMapping("/{memberId}/active")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public void updateActive(@AuthPrincipal final Long requesterId,
                             @PathVariable final Long memberId,
                             @RequestBody @Valid final AdminAccountActiveUpdateRequest request) {
        adminAccountService.updateActive(requesterId, memberId, request);
    }
}
