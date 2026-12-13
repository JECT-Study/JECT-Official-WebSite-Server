package org.ject.support.common.audit;

import org.ject.support.domain.changehistory.domain.ChangeActionType;
import org.ject.support.domain.changehistory.domain.ChangeHistoryDomain;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// 변경이력 수집이 필요한 서비스 메서드에 붙이는 어노테이션
// 사용자 또는 명시된 시스템 작업자를 식별할 수 없으면 이력을 남기지 않고 작업이 실패한다.
// 사용자 인증 정보를 확인할 수 없는 작업은 실행 경계에서 공통 AuditActorScope API로 변경 주체를 설정한다.
// 벌크 UPDATE/DELETE, executeUpdate(), 네이티브 쿼리는 영속 컨텍스트를 거치지 않아 변경이력이 수집되지 않는다. 자세한 정책은 docs/CODE_CONVENTIONS.md 참고
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Audit {

    ChangeHistoryDomain domain();

    ChangeActionType action();

    String targetId() default "";
}
