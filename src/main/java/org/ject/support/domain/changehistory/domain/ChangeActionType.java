package org.ject.support.domain.changehistory.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 변경이력/변경 상세의 작업유형
@Getter
@RequiredArgsConstructor
public enum ChangeActionType {
    CREATE("생성"),
    UPDATE("수정"),
    DELETE("삭제"),
    RESTORE("복구");

    private final String label;
}
