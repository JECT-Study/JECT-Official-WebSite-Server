package org.ject.support.admin.auth.dto;

import org.springframework.security.core.Authentication;

public record AdminLoginResult(
        Authentication authentication,
        Long memberId,
        String name,
        boolean isAdmin
) {
}
