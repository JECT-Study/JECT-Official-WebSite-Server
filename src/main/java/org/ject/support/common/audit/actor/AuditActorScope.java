package org.ject.support.common.audit.actor;

import java.util.Objects;

// 현재 스레드의 변경 주체를 임시 설정하고 범위가 끝나면 이전 상태로 복원한다.
public final class AuditActorScope implements AutoCloseable {

    private static final ThreadLocal<AuditActorScope> CURRENT_SCOPE = new ThreadLocal<>();

    private final AuditActor previousActor;
    private final AuditActorScope previousScope;
    private final Thread ownerThread;
    private boolean closed;

    private AuditActorScope(AuditActor actor) {
        this.previousActor = AuditActorContextHolder.set(Objects.requireNonNull(actor, "actor"));
        this.ownerThread = Thread.currentThread();
        this.previousScope = CURRENT_SCOPE.get();
        CURRENT_SCOPE.set(this);
    }

    public static AuditActorScope open(AuditActor actor) {
        return new AuditActorScope(actor);
    }

    public static AuditActorScope openSystem(String systemKey) {
        return open(AuditActor.system(systemKey));
    }

    public static void runWith(AuditActor actor, Runnable task) {
        Objects.requireNonNull(task, "task");
        try (AuditActorScope ignored = open(actor)) {
            task.run();
        }
    }

    public static void runAsSystem(String systemKey, Runnable task) {
        runWith(AuditActor.system(systemKey), task);
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        if (Thread.currentThread() != ownerThread) {
            throw new IllegalStateException("변경 주체 범위는 연 스레드에서 닫아야 합니다.");
        }
        if (CURRENT_SCOPE.get() != this) {
            throw new IllegalStateException("변경 주체 범위는 중첩한 순서대로 닫아야 합니다.");
        }
        AuditActorContextHolder.restore(previousActor);
        if (previousScope == null) {
            CURRENT_SCOPE.remove();
        } else {
            CURRENT_SCOPE.set(previousScope);
        }
        closed = true;
    }
}
