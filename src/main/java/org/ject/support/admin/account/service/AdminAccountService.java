package org.ject.support.admin.account.service;

import lombok.RequiredArgsConstructor;
import org.ject.support.admin.account.dto.AdminAccountActiveUpdateRequest;
import org.ject.support.admin.account.dto.AdminAccountBulkDeactivateRequest;
import org.ject.support.admin.account.dto.AdminAccountCreateRequest;
import org.ject.support.admin.account.dto.AdminAccountRoleUpdateRequest;
import org.ject.support.admin.account.dto.AdminAccountResponse;
import org.ject.support.admin.account.dto.AdminAccountUpdateRequest;
import org.ject.support.admin.account.dto.AdminAccountSearchCondition;
import org.ject.support.admin.component.AdminMemberComponent;
import org.ject.support.admin.exception.AdminErrorCode;
import org.ject.support.admin.exception.AdminException;
import org.ject.support.common.audit.Audit;
import org.ject.support.common.response.CursorPageResponse;
import org.ject.support.domain.applicant.entity.Applicant;
import org.ject.support.domain.applicant.entity.ApplicantEditor;
import org.ject.support.domain.applicant.repository.ApplicantRepository;
import org.ject.support.domain.changehistory.domain.ChangeActionType;
import org.ject.support.domain.changehistory.domain.ChangeHistoryDomain;
import org.ject.support.domain.member.MemberStatus;
import org.ject.support.domain.member.Role;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminAccountService {

    private final ApplicantRepository applicantRepository;
    private final AdminMemberComponent adminMemberComponent;
    private final PasswordEncoder passwordEncoder;

    // 관리자 계정과 필터에 맞는 전체 개수를 커서 기반으로 조회
    public CursorPageResponse<AdminAccountResponse> findAccounts(final AdminAccountSearchCondition condition) {
        validateBackofficeRoles(condition.roles());
        int size = condition.getSizeOrDefault();
        var accounts = applicantRepository.findAccounts(condition, size + 1);
        boolean hasNext = accounts.size() > size;
        var pageContent = hasNext ? accounts.subList(0, size) : accounts;
        Long nextCursor = hasNext ? pageContent.get(pageContent.size() - 1).id() : null;
        List<AdminAccountResponse> content = pageContent.stream()
                .map(AdminAccountResponse::from)
                .toList();
        long totalCount = applicantRepository.countAccounts(condition);
        return CursorPageResponse.of(content, size, hasNext, nextCursor, totalCount);
    }

    public AdminAccountResponse findAccount(final Long memberId) {
        final Applicant applicant = adminMemberComponent.getRequiredBackofficeMemberById(memberId);
        return AdminAccountResponse.from(applicant);
    }

    @Transactional
    @Audit(domain = ChangeHistoryDomain.ADMIN_ACCOUNT, action = ChangeActionType.CREATE)
    public void createAccount(final AdminAccountCreateRequest request) {
        validateBackofficeRole(request.role());
        validateEmailUniqueness(request);

        final String encodedPassword = passwordEncoder.encode(request.password());
        applicantRepository.save(request.toEntity(encodedPassword));
    }

    @Transactional
    @Audit(domain = ChangeHistoryDomain.ADMIN_ACCOUNT, action = ChangeActionType.UPDATE)
    public void updateAccount(final Long requesterId,
                              final Long memberId,
                              final AdminAccountUpdateRequest request) {
        validateBackofficeRole(request.role());
        validateNotLockingSelf(requesterId, memberId, request.active());
        validateNotChangingOwnAdminRole(requesterId, memberId, request.role());

        final Applicant applicant = adminMemberComponent.getRequiredBackofficeMemberById(memberId);

        final MemberStatus status = request.active() ? MemberStatus.ACTIVE : MemberStatus.LOCKED;
        final ApplicantEditor editor = applicant.toEditor()
                .name(request.normalizeName())
                .role(request.role())
                .status(status)
                .build();

        applicant.edit(editor);
    }

    @Transactional
    @Audit(domain = ChangeHistoryDomain.ADMIN_ACCOUNT, action = ChangeActionType.UPDATE)
    public void updateRole(final Long memberId, final AdminAccountRoleUpdateRequest request) {
        validateBackofficeRole(request.role());

        final Applicant applicant = adminMemberComponent.getRequiredBackofficeMemberById(memberId);

        final ApplicantEditor editor = applicant.toEditor()
                .role(request.role())
                .build();

        applicant.edit(editor);
    }

    @Transactional
    public void updateActive(final Long requesterId,
                             final Long memberId,
                             final AdminAccountActiveUpdateRequest request) {
        validateNotLockingSelf(requesterId, memberId, request.active());

        final MemberStatus status = toMemberStatus(request.active());

        // 상태 변경이 REQUIRES_NEW에서 확정되므로 변경이력은 changeMemberStatus 메서드에서 수집한다. (CODE_CONVENTIONS.md 참고)
        adminMemberComponent.changeMemberStatus(memberId, status);
    }

    @Transactional
    @Audit(domain = ChangeHistoryDomain.ADMIN_ACCOUNT, action = ChangeActionType.UPDATE)
    public void deactivateAccounts(final Long requesterId,
                                   final List<AdminAccountBulkDeactivateRequest> requests) {
        requests.forEach(request -> validateNotLockingSelf(requesterId, request.memberId(), false));

        final List<Applicant> applicants = requests.stream()
                .map(request -> adminMemberComponent.getRequiredBackofficeMemberById(request.memberId()))
                .toList();

        adminMemberComponent.changeMemberStatuses(applicants, MemberStatus.LOCKED);
    }

    private MemberStatus toMemberStatus(final Boolean active) {
        return active ? MemberStatus.ACTIVE : MemberStatus.LOCKED;
    }

    private void validateNotLockingSelf(final Long requesterId,
                                        final Long memberId,
                                        final boolean active) {
        if (!active && requesterId.equals(memberId)) {
            throw new AdminException(AdminErrorCode.CANNOT_LOCK_SELF);
        }
    }

    private void validateNotChangingOwnAdminRole(final Long requesterId,
                                                final Long memberId,
                                                final Role role) {
        if (requesterId.equals(memberId) && role != Role.ADMIN) {
            throw new AdminException(AdminErrorCode.CANNOT_CHANGE_OWN_ADMIN_ROLE);
        }
    }

    private void validateBackofficeRole(final Role role) {
        if (!role.isBackoffice()) {
            throw new AdminException(AdminErrorCode.INVALID_ADMIN_ACCOUNT_ROLE);
        }
    }

    private void validateBackofficeRoles(final List<Role> roles) {
        if (roles == null || roles.isEmpty()) {
            return;
        }

        if (roles.stream().anyMatch(role -> !role.isBackoffice())) {
            throw new AdminException(AdminErrorCode.INVALID_ADMIN_ACCOUNT_ROLE);
        }
    }

    private void validateEmailUniqueness(final AdminAccountCreateRequest request) {
        if (applicantRepository.existsByEmail(request.email())) {
            throw new AdminException(AdminErrorCode.DUPLICATE_ADMIN_EMAIL);
        }
    }

}
