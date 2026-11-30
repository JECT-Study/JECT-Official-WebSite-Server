package org.ject.support.common.audit.actor;

import org.ject.support.common.security.CustomUserDetails;
import org.ject.support.common.exception.GlobalException;
import static org.ject.support.common.exception.GlobalErrorCode.AUTHENTICATION_REQUIRED;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

// 현재 인증 정보나 스레드 범위에서 변경이력에 기록할 주체를 결정한다.
@Component
public class AuditActorResolver {

    public AuditActor resolveCurrentActor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        AuditActor systemActor = AuditActorContextHolder.get();
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication.getPrincipal() instanceof String principal && "anonymousUser".equals(principal))) {
            if (systemActor != null) {
                throw new IllegalStateException("사용자와 시스템 작업자를 동시에 설정할 수 없습니다.");
            }
            if (authentication.getPrincipal() instanceof CustomUserDetails userDetails
                    && userDetails.getApplicantId() != null) {
                return AuditActor.user(userDetails.getApplicantId());
            }
            throw new GlobalException(AUTHENTICATION_REQUIRED);
        }
        if (systemActor != null) {
            return systemActor;
        }
        throw new GlobalException(AUTHENTICATION_REQUIRED);
    }
}
