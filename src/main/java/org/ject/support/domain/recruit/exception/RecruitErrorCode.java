package org.ject.support.domain.recruit.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.ject.support.common.exception.ErrorCode;
import org.springframework.http.HttpStatus;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Getter
@AllArgsConstructor
public enum RecruitErrorCode implements ErrorCode {
    NOT_FOUND_RECRUIT(NOT_FOUND, "RECRUIT-1", "모집 공고를 찾을 수 없습니다."),
    DUPLICATED_JOB_FAMILY(CONFLICT, "RECRUIT-2", "이미 모집중인 직군입니다."),
    UPDATE_NOT_ALLOW_FOR_CLOSED(CONFLICT, "RECRUIT-3", "마감된 모집 정보는 수정할 수 없습니다."),
    INVALID_RECRUIT_TYPE_DETAIL(BAD_REQUEST, "RECRUIT-4", "모집 유형과 모집 사유 조합이 올바르지 않습니다."),
    INVALID_APPLY_MANAGEMENT_STATUS(BAD_REQUEST, "RECRUIT-5", "지원서 관리에서 조회할 수 없는 지원 상태입니다."),
    INVALID_JOB_FAMILY(BAD_REQUEST, "RECRUIT-6", "모집 유형에서 지원하지 않는 직군입니다."),
    ALREADY_CLOSED(CONFLICT, "RECRUIT-7", "이미 종료된 모집 공고입니다."),
    INVALID_RECRUIT_SEMESTER(BAD_REQUEST, "RECRUIT-8", "모집 유형에 맞는 기수를 지정해주세요."),
    RECRUIT_TYPE_EDIT_NOT_ALLOWED(CONFLICT, "RECRUIT-9", "모집 유형과 기수는 변경할 수 없습니다."),
    UNDECIDED_SELECTION_RESULT(CONFLICT, "RECRUIT-10", "최종 선정 결과가 확정되지 않은 제출완료 지원서가 있습니다."),
    RECRUIT_COMPLETION_FAILED(CONFLICT, "RECRUIT-11", "구성원 등록에 실패하여 모집확정이 취소되었습니다."),
    CLOSED_RECRUIT_APPLICATION_CHANGE_NOT_ALLOWED(CONFLICT, "RECRUIT-12", "모집완료 공고의 지원서와 지원자 정보는 변경할 수 없습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
