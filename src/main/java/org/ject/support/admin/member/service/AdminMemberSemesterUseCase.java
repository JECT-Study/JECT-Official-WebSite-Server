package org.ject.support.admin.member.service;

import static org.ject.support.domain.member.exception.MemberErrorCode.*;

import java.util.List;

import org.ject.support.admin.member.dto.command.EditMemberActivityCommand;
import org.ject.support.admin.member.dto.command.EditMemberCommand;
import org.ject.support.admin.member.dto.command.EditMemberSemesterCommand;
import org.ject.support.admin.member.dto.projection.SearchMemberSemesterProjection;
import org.ject.support.admin.member.dto.projection.MemberSemesterProjection;
import org.ject.support.admin.member.dto.request.CreateMemberSemesterRequest;
import org.ject.support.admin.member.dto.request.DeleteMembersRequest;
import org.ject.support.admin.member.dto.request.EditEventParticipationRequest;
import org.ject.support.admin.member.dto.request.EditMemberSemesterRequest;
import org.ject.support.admin.member.dto.request.MemberSemesterSearchCondition;
import org.ject.support.admin.member.dto.response.SearchMemberSemesterResponse;
import org.ject.support.admin.member.dto.response.MemberSemesterResponse;
import org.ject.support.admin.member.dto.response.TeamResponse;
import org.ject.support.admin.member.dto.result.DeleteMembersResult;
import org.ject.support.admin.member.dto.result.MemberPageResult;
import org.ject.support.common.response.CursorPageResponse;
import org.ject.support.common.audit.Audit;
import org.ject.support.domain.changehistory.domain.ChangeActionType;
import org.ject.support.domain.changehistory.domain.ChangeHistoryDomain;
import org.ject.support.domain.member.ActivityStatus;
import org.ject.support.domain.member.MemberType;
import org.ject.support.domain.member.entity.MemberActivity;
import org.ject.support.domain.member.entity.EventParticipation;
import org.ject.support.domain.recruit.domain.SemesterEvent;
import org.ject.support.domain.member.exception.MemberException;
import org.ject.support.domain.recruit.service.SemesterInquiryUsecase;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AdminMemberSemesterUseCase {

	private final AdminMemberService adminMemberService;
	private final AdminMemberActivityService adminMemberActivityService;
	private final AdminMemberTeamService adminMemberTeamService;
	private final SemesterInquiryUsecase semesterInquiryUsecase;

	// 일반 구성원 생성 흐름 처리
	@Transactional
	@Audit(domain = ChangeHistoryDomain.MEMBER, action = ChangeActionType.CREATE)
	public void createMemberSemester(CreateMemberSemesterRequest request) {
		// 유효성 검증
		semesterInquiryUsecase.getSemester(request.semesterId());
		validateTeam(request.semesterId(), request.teamId());

		// email 기준 기존 Member 조회 또는 신규 생성
		Long memberId = adminMemberService.findOrCreateMember(request);

		// memberId 기준 MemberActivity와 MemberSemester 생성 및 저장
		adminMemberActivityService.createMemberSemesterActivity(request, memberId);
	}

	// 일반 구성원 단건 조회 흐름 처리
	@Transactional(readOnly = true)
	public MemberSemesterResponse getMemberSemester(Long memberActivityId) {
		MemberSemesterProjection memberSemester = adminMemberActivityService.getMemberSemester(memberActivityId);
		List<SemesterEvent> semesterEvents = semesterInquiryUsecase.getSemesterEvents(memberSemester.semesterId());
		List<EventParticipation> eventParticipations = adminMemberActivityService.getEventParticipations(memberActivityId);
		return MemberSemesterResponse.of(memberSemester, semesterEvents, eventParticipations);
	}


	// 일반 구성원 목록 조회 (커서 기반 페이징)
	@Transactional(readOnly=true)
	public CursorPageResponse<SearchMemberSemesterResponse> searchMemberSemester(
		MemberSemesterSearchCondition condition
	) {
		// 유효성 검증
		validateSemester(condition.semesterId());
		validateSearchTeam(condition.semesterId(), condition.teamId());
		validateStatus(condition.activityStatus(), MemberType.SEMESTER);
		// size만큼 조회 + 전체 행 수 조회
		MemberPageResult<SearchMemberSemesterProjection> pageResult =
			adminMemberActivityService.searchMemberSemesterList(condition);
		return pageResult.toCursorPageResponse(
			condition.getSizeOrDefault(),
			SearchMemberSemesterResponse::from,
			SearchMemberSemesterProjection::memberActivityId
		);
	}

	// 기수 존재 여부를 확인하고 소속 팀 목록 조회
	@Transactional(readOnly = true)
	public List<TeamResponse> getTeams(Long semesterId) {
		semesterInquiryUsecase.getSemester(semesterId);
		return adminMemberTeamService.getTeams(semesterId);
	}

	// 일반 구성원 정보 수정
	@Transactional
	@Audit(domain = ChangeHistoryDomain.MEMBER, action = ChangeActionType.UPDATE)
	public void editMemberSemester(Long memberActivityId, EditMemberSemesterRequest request) {
		MemberActivity memberActivity = adminMemberActivityService.getMemberSemesterActivity(memberActivityId);
		Long semesterId = request.semesterId() != null
			? request.semesterId()
			: memberActivity.getMemberSemester().getSemesterId();

		if (request.semesterId() != null) semesterInquiryUsecase.getSemester(request.semesterId());
		if (request.teamId() != null) validateTeam(semesterId, request.teamId());

		Long memberId = adminMemberActivityService.editMemberSemesterActivity(
			memberActivity,
			EditMemberActivityCommand.from(request),
			EditMemberSemesterCommand.from(request),
			request.activityStatus()
		);
		adminMemberService.editMember(memberId, EditMemberCommand.from(request));
	}

	// 일반 구성원 행사 참여 상태 수정 처리
	@Transactional
	public void editEventParticipation(Long memberActivityId, EditEventParticipationRequest request) {
		MemberActivity memberActivity = adminMemberActivityService.getMemberSemesterActivityWithParticipations(memberActivityId);
		Long semesterId = memberActivity.getMemberSemester().getSemesterId();
		SemesterEvent semesterEvent = semesterInquiryUsecase.getSemesterEvent(semesterId, request.semesterEventId());
		if (request.participationStatus() != null && !request.participationStatus().canApplyTo(semesterEvent.getType())) {
			throw new MemberException(INVALID_EVENT_PARTICIPATION_STATUS);
		}
		adminMemberActivityService.editEventParticipation(memberActivity, request.semesterEventId(), request.participationStatus());
	}

	// 일반 구성원 단건 삭제
	@Transactional
	@Audit(domain = ChangeHistoryDomain.MEMBER, action = ChangeActionType.DELETE)
	public void deleteMemberSemester(Long memberActivityId) {
		Long memberId = adminMemberActivityService.deleteMemberActivity(memberActivityId, MemberType.SEMESTER);
		adminMemberService.deleteMemberIfNoActivity(memberId);
	}

	// 일반 구성원 일괄 삭제
	@Transactional
	@Audit(domain = ChangeHistoryDomain.MEMBER, action = ChangeActionType.DELETE)
	public int deleteMemberSemesterList(DeleteMembersRequest request) {
		DeleteMembersResult result = adminMemberActivityService.deleteMemberActivities(
			request.memberActivityIds(),
			MemberType.SEMESTER
		);
		adminMemberService.deleteMembersIfNoActivity(result.memberIds());
		return result.deletedCount();
	}

	/*
	유틸 함수
	 */

	// 존재하는 기수인지 검증
	private void validateSemester(Long semesterId) {
		if(semesterId == null){
			return;
		}
		// 존재하지 않으면 semester 도메인에서 예외 처리
		semesterInquiryUsecase.getSemester(semesterId);
	}

	// 선택한 팀의 기수 소속 검증
	private void validateTeam(Long semesterId, Long teamId) {
		if (teamId == null) {
			return;
		}

		if (!adminMemberTeamService.getTeamIdsBySemesterId(semesterId).contains(teamId)) {
			throw new MemberException(NOT_FOUND_TEAM_OF_SEMESTER);
		}
	}

	// 조회 필터 팀의 기수 소속 및 유효성 검증
	private void validateSearchTeam(Long semesterId, Long teamId) {
		if(teamId == null){
			return;
		}

		// 팀이 있는데 기수가 없으면 잘못된 요청
		if (semesterId == null) {
			throw new MemberException(REQUIRED_SEMESTER_FOR_TEAM_FILTER);
		}

		List<Long> validTeamIds = adminMemberTeamService.getTeamIdsBySemesterId(semesterId);
		if(!validTeamIds.contains(teamId)) {
			throw new MemberException(NOT_FOUND_TEAM_OF_SEMESTER);
		}
	}

	// 구성원 유형에서 허용되는 활동 상태인지 검증
	private void validateStatus(ActivityStatus status, MemberType type) {
		if (status != null && !status.isAvailableFor(type)) {
			throw new MemberException(INVALID_ACTIVITY_STATUS);
		}
	}

}
