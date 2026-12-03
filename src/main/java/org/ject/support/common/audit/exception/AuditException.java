package org.ject.support.common.audit.exception;

import org.ject.support.common.exception.BusinessException;
import org.ject.support.common.exception.ErrorCode;

public class AuditException extends BusinessException {
    public AuditException(final ErrorCode errorCode) {
        super(errorCode);
    }
}
