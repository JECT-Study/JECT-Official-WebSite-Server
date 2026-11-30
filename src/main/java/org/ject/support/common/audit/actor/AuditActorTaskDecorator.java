package org.ject.support.common.audit.actor;

import java.util.Objects;
import org.springframework.core.task.TaskDecorator;

// executor 또는 scheduler 작업의 변경 주체를 설정하고 실행 후 복원하도록 감싼다.
public class AuditActorTaskDecorator implements TaskDecorator {

    private final AuditActor actor;
    private final boolean inheritActor;

    public AuditActorTaskDecorator(String systemKey) {
        this(AuditActor.system(systemKey), false);
    }

    public AuditActorTaskDecorator(AuditActor actor) {
        this(actor, false);
    }

    private AuditActorTaskDecorator(AuditActor actor, boolean inheritActor) {
        this.actor = actor;
        this.inheritActor = inheritActor;
    }

    // 이미 설정된 작업자를 하위 executor 작업에 전달한다.
    public static AuditActorTaskDecorator propagating() {
        return new AuditActorTaskDecorator(null, true);
    }

    @Override
    public Runnable decorate(Runnable runnable) {
        Objects.requireNonNull(runnable, "runnable");
        AuditActor actorForTask = inheritActor ? AuditActorContextHolder.get() : actor;
        if (actorForTask == null) {
            return runnable;
        }
        return () -> AuditActorScope.runWith(actorForTask, runnable);
    }
}
