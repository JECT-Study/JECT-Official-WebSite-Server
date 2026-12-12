package org.ject.support.admin.member.dto.result;

import java.util.Set;

public record DeleteMembersResult(Set<Long> memberIds, int deletedCount) {
}
