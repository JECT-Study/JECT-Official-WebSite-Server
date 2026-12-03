package org.ject.support.common.audit.actor;

import org.ject.support.common.audit.exception.AuditErrorCode;
import org.ject.support.common.audit.exception.AuditException;
import org.ject.support.common.security.CustomUserDetails;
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
                throw actorResolutionFailed();
            }
            if (authentication.getPrincipal() instanceof CustomUserDetails userDetails
                    && userDetails.getApplicantId() != null) {
                return AuditActor.user(userDetails.getApplicantId());
            }
            throw actorResolutionFailed();
        }
        if (systemActor != null) {
            return systemActor;
        }
        throw actorResolutionFailed();
    }

    private AuditException actorResolutionFailed() {
        return new AuditException(AuditErrorCode.AUDIT_ACTOR_RESOLUTION_FAILED);
    }
}
