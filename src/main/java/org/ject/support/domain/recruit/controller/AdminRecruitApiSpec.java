package org.ject.support.domain.recruit.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.ject.support.domain.recruit.dto.ApplyManagementRecruitSearchCondition;
import org.ject.support.domain.recruit.dto.RecruitRegisterRequest;
import org.ject.support.domain.recruit.dto.RecruitUpdateRequest;
import org.ject.support.domain.recruit.dto.ApplyManagementRecruitsResponse;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

@Tag(name = "Admin Recruit", description = "어드민 모집 API")
public interface AdminRecruitApiSpec {

    @Operation(
            summary = "모집 등록",
            description = "모집 정보를 등록합니다.")
    void registerRecruit(@RequestBody @Valid List<RecruitRegisterRequest> requests);

    @Operation(
            summary = "지원서 관리용 모집공고 목록 조회",
            description = "모집 유형과 직군으로 공고를 검색하고 제출 지원서의 선정 결과 통계를 함께 조회합니다.")
    ApplyManagementRecruitsResponse searchApplyManagementRecruits(
            @ModelAttribute @Valid ApplyManagementRecruitSearchCondition condition);

    @Operation(
            summary = "모집 수정",
            description = "모집 정보를 수정합니다.")
    void updateRecruit(@PathVariable Long recruitId, @RequestBody @Valid RecruitUpdateRequest request);

    @Operation(
            summary = "모집 취소",
            description = "모집 정보를 제거합니다.")
    void cancelRecruit(@PathVariable Long recruitId);

    @Operation(summary = "모집확정",
            description = "제출완료 지원서의 선정 결과를 검증하고 합격자를 구성원으로 등록한 뒤 모집을 종료합니다. "
                    + "예비합격자는 불합격 처리하며, 실패 시 전체 작업을 롤백합니다. "
                    + "합격자 등록으로 발생한 구성원 변경이력도 기록합니다.")
    void completeRecruit(@PathVariable Long recruitId);
}
