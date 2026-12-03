package org.ject.support.common.audit.actor;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.ject.support.common.exception.GlobalErrorCode.AUTHENTICATION_REQUIRED;

import java.util.List;
import org.ject.support.common.exception.GlobalException;
import org.ject.support.common.security.CustomUserDetails;
import org.ject.support.domain.member.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class AuditActorResolverTest {

    private final AuditActorResolver resolver = new AuditActorResolver();

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        AuditActorContextHolder.restore(null);
    }

    @Test
    void 인증된_principal이_CustomUserDetails가_아니면_인증_필수_예외를_던진다() {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("unexpected-principal", "credentials", List.of())
        );

        assertAuthenticationRequired();
    }

    @Test
    void applicantId가_없는_인증_사용자는_인증_필수_예외를_던진다() {
        CustomUserDetails userDetails = new CustomUserDetails("audit@test.com", null, Role.SEMESTER);
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(userDetails, "", userDetails.getAuthorities())
        );

        assertAuthenticationRequired();
    }

    @Test
    void 인증_정보와_시스템_작업자가_모두_없으면_인증_필수_예외를_던진다() {
        SecurityContextHolder.clearContext();

        assertAuthenticationRequired();
    }

    private void assertAuthenticationRequired() {
        assertThatThrownBy(resolver::resolveCurrentActor)
            .isInstanceOf(GlobalException.class)
            .extracting(exception -> ((GlobalException) exception).getErrorCode())
            .isEqualTo(AUTHENTICATION_REQUIRED);
    }
}
