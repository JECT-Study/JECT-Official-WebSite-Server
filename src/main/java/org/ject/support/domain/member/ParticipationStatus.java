package org.ject.support.domain.member;

import org.ject.support.domain.recruit.domain.SemesterEventType;

public enum ParticipationStatus {
	ATTENDED(SemesterEventType.EVENT),
	ABSENT(SemesterEventType.EVENT),
	PARTICIPATED(SemesterEventType.SURVEY),
	NOT_PARTICIPATED(SemesterEventType.SURVEY);

	private final SemesterEventType eventType;

	ParticipationStatus(SemesterEventType eventType) {
		this.eventType = eventType;
	}

	// 행사 유형에 맞는 참여 상태인지 확인
	public boolean canApplyTo(SemesterEventType eventType) {
		return this.eventType == eventType;
	}
}
