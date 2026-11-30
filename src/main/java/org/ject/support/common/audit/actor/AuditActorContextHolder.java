package org.ject.support.common.audit.actor;

// 현재 스레드에서 사용할 변경 주체를 보관한다.
public final class AuditActorContextHolder {

    private static final ThreadLocal<AuditActor> ACTOR = new ThreadLocal<>();

    private AuditActorContextHolder() {
    }

    public static AuditActor get() {
        return ACTOR.get();
    }

    static AuditActor set(AuditActor actor) {
        AuditActor previous = ACTOR.get();
        ACTOR.set(actor);
        return previous;
    }

    static void restore(AuditActor previous) {
        if (previous == null) {
            ACTOR.remove();
        } else {
            ACTOR.set(previous);
        }
    }

}
