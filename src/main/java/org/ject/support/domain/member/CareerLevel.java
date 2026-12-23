package org.ject.support.domain.member;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CareerLevel {
	JOB_SEEKING("취업 준비 중"),
	JUNIOR("주니어(1-3년차)"),
	MIDDLE("미들(4-7년차)"),
	SENIOR("시니어(8년차~)");

	private final String description;
}
