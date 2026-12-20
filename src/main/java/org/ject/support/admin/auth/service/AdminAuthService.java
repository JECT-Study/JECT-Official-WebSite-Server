package org.ject.support.admin.auth.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.ject.support.common.security.jwt.JwtTokenProvider;
import org.ject.support.admin.auth.dto.AdminLoginResult;
import org.ject.support.admin.auth.dto.AdminLoginResponse;
import org.ject.support.admin.component.AdminMemberComponent;
import org.ject.support.admin.exception.AdminErrorCode;
import org.ject.support.admin.exception.AdminException;
import org.ject.support.domain.applicant.entity.Applicant;
import org.ject.support.domain.member.MemberStatus;
import org.ject.support.domain.member.Role;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminAuthService {

    private final RedisTemplate<String, String> redisTemplate;
    private final AdminMemberComponent adminMemberComponent;
    private final JwtTokenProvider jwtTokenProvider;
    private final PasswordEncoder passwordEncoder;

    private static final String ADMIN_LOGIN_PASSWORD_FAIL_COUNT_KEY_PREFIX = "admin-login-password-fail-count:";
    private static final String ADMIN_LOGIN_PASSWORD_BLOCK_KEY_PREFIX = "admin-login-password-block:";
    private static final int ADMIN_LOGIN_PASSWORD_MAX_FAILURE_COUNT = 5;
    private static final long ADMIN_LOGIN_PASSWORD_BLOCK_TIME = 60 * 60;

    @Transactional
    public AdminLoginResult authenticateAdmin(String email, String password) {
        validateLoginAttemptLimit(email);

        Applicant applicant = adminMemberComponent.findBackofficeMemberByEmail(email)
                .orElseThrow(() -> handleInvalidAdminCredentials(email));

        if (!passwordEncoder.matches(password, applicant.getPin())) {
            throw handleInvalidAdminCredentials(email);
        }

        checkMemberStatus(applicant);
        clearLoginFailState(email);

        Authentication authentication = jwtTokenProvider.createAuthenticationByApplicant(applicant);
        return new AdminLoginResult(authentication, applicant.getId(), applicant.getName(), applicant.getRole() == Role.ADMIN);
    }

    // 현재 계정 상태를 확인하고 DB 기준 이름과 관리자 여부 조회
    public AdminLoginResponse getAdminAuth(Long applicantId) {
        Applicant applicant = adminMemberComponent.getRequiredBackofficeMemberById(applicantId);
        checkMemberStatus(applicant);
        return new AdminLoginResponse(applicant.getId(), applicant.getName(), applicant.getRole() == Role.ADMIN);
    }

    private AdminException handleInvalidAdminCredentials(String email) {
        String failCountKey = ADMIN_LOGIN_PASSWORD_FAIL_COUNT_KEY_PREFIX + email;
        Long failCount = redisTemplate.opsForValue().increment(failCountKey);

        if (Long.valueOf(1L).equals(failCount)) {
            redisTemplate.expire(failCountKey, Duration.ofSeconds(ADMIN_LOGIN_PASSWORD_BLOCK_TIME));
        }

        if (failCount != null && failCount >= ADMIN_LOGIN_PASSWORD_MAX_FAILURE_COUNT) {
            String blockKey = ADMIN_LOGIN_PASSWORD_BLOCK_KEY_PREFIX + email;
            redisTemplate.opsForValue().set(blockKey, "1", Duration.ofSeconds(ADMIN_LOGIN_PASSWORD_BLOCK_TIME));
            throw new AdminException(AdminErrorCode.LOGIN_ATTEMPT_LIMITED);
        }

        return new AdminException(AdminErrorCode.INVALID_ADMIN_CREDENTIALS);
    }

    private void validateLoginAttemptLimit(String email) {
        String blockKey = ADMIN_LOGIN_PASSWORD_BLOCK_KEY_PREFIX + email;

        if (Boolean.TRUE.equals(redisTemplate.hasKey(blockKey))) {
            throw new AdminException(AdminErrorCode.LOGIN_ATTEMPT_LIMITED);
        }
    }

    private void clearLoginFailState(String email) {
        redisTemplate.delete(ADMIN_LOGIN_PASSWORD_FAIL_COUNT_KEY_PREFIX + email);
        redisTemplate.delete(ADMIN_LOGIN_PASSWORD_BLOCK_KEY_PREFIX + email);
    }

    private void checkMemberStatus(Applicant applicant) {
        if (applicant.getStatus() == MemberStatus.LOCKED) {
            throw new AdminException(AdminErrorCode.LOCKED_ADMIN);
        }
    }
}
