package org.ject.support.common.audit.actor;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.ject.support.common.audit.exception.AuditErrorCode.AUDIT_ACTOR_RESOLUTION_FAILED;

import java.util.List;
import org.ject.support.common.audit.exception.AuditException;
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
    void 인증된_principal이_CustomUserDetails가_아니면_변경이력_작업자_식별_실패_예외를_던진다() {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("unexpected-principal", "credentials", List.of())
        );

        assertActorResolutionFailed();
    }

    @Test
    void applicantId가_없는_인증_사용자는_변경이력_작업자_식별_실패_예외를_던진다() {
        CustomUserDetails userDetails = new CustomUserDetails("audit@test.com", null, Role.SEMESTER);
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(userDetails, "", userDetails.getAuthorities())
        );

        assertActorResolutionFailed();
    }

    @Test
    void 인증_정보와_시스템_작업자가_모두_없으면_변경이력_작업자_식별_실패_예외를_던진다() {
        SecurityContextHolder.clearContext();

        assertActorResolutionFailed();
    }

    @Test
    void 사용자와_시스템_작업자가_동시에_설정되면_변경이력_작업자_식별_실패_예외를_던진다() {
        CustomUserDetails userDetails = new CustomUserDetails("audit@test.com", 1L, Role.SEMESTER);
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(userDetails, "", userDetails.getAuthorities())
        );
        AuditActorContextHolder.set(AuditActor.system("RECRUIT_SCHEDULER"));

        assertActorResolutionFailed();
    }

    private void assertActorResolutionFailed() {
        assertThatThrownBy(resolver::resolveCurrentActor)
            .isInstanceOf(AuditException.class)
            .extracting(exception -> ((AuditException) exception).getErrorCode())
            .isEqualTo(AUDIT_ACTOR_RESOLUTION_FAILED);
    }
}
