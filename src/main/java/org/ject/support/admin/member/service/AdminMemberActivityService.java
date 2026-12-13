package org.ject.support.admin.member.service;

import static org.ject.support.domain.member.exception.MemberErrorCode.*;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.ject.support.admin.member.dto.projection.MemberMakersDetailProjection;
import org.ject.support.admin.member.dto.projection.MemberMakersListProjection;
import org.ject.support.admin.member.dto.projection.MemberSupportersDetailProjection;
import org.ject.support.admin.member.dto.projection.MemberSupportersListProjection;
import org.ject.support.admin.member.dto.projection.MemberSemesterProjection;
import org.ject.support.admin.member.dto.projection.SearchMemberSemesterProjection;
import org.ject.support.admin.member.dto.request.CreateMemberMakersRequest;
import org.ject.support.admin.member.dto.request.CreateMemberSemesterRequest;
import org.ject.support.admin.member.dto.request.CreateMemberSupportersRequest;
import org.ject.support.admin.member.dto.request.CreateRecruitMemberRequest;
import org.ject.support.admin.member.dto.request.MemberMakersListRequest;
import org.ject.support.admin.member.dto.request.MemberSemesterSearchCondition;
import org.ject.support.admin.member.dto.request.MemberSupportersListRequest;
import org.ject.support.admin.member.dto.result.DeleteMembersResult;
import org.ject.support.admin.member.dto.result.MemberPageResult;
import org.ject.support.common.audit.Audit;
import org.ject.support.domain.member.ActivityStatus;
import org.ject.support.domain.member.MemberType;
import org.ject.support.domain.member.ParticipationStatus;
import org.ject.support.domain.changehistory.domain.ChangeActionType;
import org.ject.support.domain.changehistory.domain.ChangeHistoryDomain;
import org.ject.support.admin.member.dto.command.EditMemberActivityCommand;
import org.ject.support.admin.member.dto.command.EditMemberMakersCommand;
import org.ject.support.admin.member.dto.command.EditMemberSemesterCommand;
import org.ject.support.admin.member.dto.command.EditMemberSupportersActivityCommand;
import org.ject.support.domain.member.entity.MemberActivity;
import org.ject.support.domain.member.entity.EventParticipation;
import org.ject.support.domain.member.exception.MemberErrorCode;
import org.ject.support.domain.member.exception.MemberException;
import org.ject.support.domain.member.repository.MemberActivityRepository;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminMemberActivityService {

	private final MemberActivityRepository memberActivityRepository;

	// 모집확정 대상의 유형별 기존 활동 중복 검증
	public void validateRecruitMemberActivity(CreateRecruitMemberRequest request, Long memberId) {
		switch (request.recruitType()) {
			case SEMESTER -> validateDuplicateSemesterActivity(memberId, request.semesterId());
			case MAKERS -> validateDuplicateActiveMakersActivity(memberId);
			case SUPPORTERS -> validateDuplicateActiveSupportersActivity(memberId);
		}
	}

	// 합격자의 공고 유형에 맞는 활동과 관리 정보를 생성하고 DB 제약 검증
	public void createRecruitMemberActivity(CreateRecruitMemberRequest request, Long memberId) {
		validateRecruitMemberActivity(request, memberId);
		MemberActivity activity = switch (request.recruitType()) {
			case SEMESTER -> MemberActivity.createSemesterActivity(memberId, request.jobFamily(),
					request.recruitTypeDetail(), ActivityStatus.ACTIVE, request.careerDetails(),
					request.experiencePeriod(), request.memo(), request.semesterId(), null);
			case MAKERS -> MemberActivity.createMakersActivity(memberId, request.jobFamily(),
					request.recruitTypeDetail(), ActivityStatus.ACTIVE, request.careerDetails(),
					request.experiencePeriod(), request.memo(), null, null, null, null, null, null, null, null, null);
			case SUPPORTERS -> MemberActivity.createSupportersActivity(memberId, request.jobFamily(),
					request.recruitTypeDetail(), ActivityStatus.ACTIVE, null, null, null, request.memo());
		};
		memberActivityRepository.saveAndFlush(activity);
	}

	public void createMemberSemesterActivity(CreateMemberSemesterRequest request, Long memberId) {
		// 추가하려는 대상이 같은 기수에 이미 등록되어있는지 중복 검증
		validateDuplicateSemesterActivity(memberId, request.semesterId());

		// MemberActivity생성, 내부에서 MemberSemester 생성
		MemberActivity memberActivity = MemberActivity.createSemesterActivity(
			memberId,
			request.jobFamily(),
			request.recruitTypeDetail(),
			request.activityStatus(),
			request.careerDetails(),
			request.experiencePeriod(),
			request.memo(),
			request.semesterId(),
			request.teamId()
		);

		memberActivityRepository.save(memberActivity);
	}

	// 메이커스팀 구성원 추가
	public void createMemberMakersActivity(CreateMemberMakersRequest request, Long memberId) {
		// ACTIVE 상태로 추가할 때 기존 활동 중 이력 검증
		if (ActivityStatus.isActive(request.activityStatus())) {
			validateDuplicateActiveMakersActivity(memberId);
		}

		// MemberActivity생성, 내부에서 MemberMakers 생성
		MemberActivity memberActivity = MemberActivity.createMakersActivity(
			memberId,
			request.jobFamily(),
			request.recruitTypeDetail(),
			request.activityStatus(),
			request.careerDetails(),
			request.experiencePeriod(),
			request.memo(),
			request.makersTeam(),
			request.mentoringAvailability(),
			request.projectSupplementAvailability(),
			request.speakerAvailability(),
			request.careerLevel(),
			request.skills(),
			request.company(),
			request.expertTopics(),
			request.activityCertNumber()
		);

		memberActivityRepository.save(memberActivity);
	}

	// 운영 서포터즈 구성원 추가
	public void createMemberSupportersActivity(CreateMemberSupportersRequest request, Long memberId) {
		// 운영 서포터즈 타입과 ACTIVE 중복 여부 검증
		if (ActivityStatus.isActive(request.activityStatus())) {
			validateDuplicateActiveSupportersActivity(memberId);
		}

		// MemberActivity생성, 내부에서 MemberSupporters 생성
		MemberActivity memberActivity = MemberActivity.createSupportersActivity(
			memberId,
			request.jobFamily(),
			request.recruitTypeDetail(),
			request.activityStatus(),
			request.startDate(),
			request.endDate(),
			request.activityCertNumber(),
			request.memo()
		);

		memberActivityRepository.save(memberActivity);
	}

	// 동적 필터로 일반 구성원 목록 조회
	public MemberPageResult<SearchMemberSemesterProjection> searchMemberSemesterList(
		MemberSemesterSearchCondition condition
	) {
		// size+1로 조회 (다음 페이지 유무 확인)
		List<SearchMemberSemesterProjection> projections =
			memberActivityRepository.searchMemberSemesters(condition, condition.getSizeOrDefault()+1);
		long totalCount = memberActivityRepository.countMemberSemesters(condition);
		return MemberPageResult.of(projections, totalCount);
	}

	// 일반 구성원 단건 조회
	public MemberSemesterProjection getMemberSemester(Long memberActivityId) {
		return memberActivityRepository.findMemberSemester(memberActivityId)
			.orElseThrow(() -> new MemberException(NOT_FOUND_MEMBER_SEMESTER_ACTIVITY));
	}

	// 일반 구성원 행사 참여 이력 조회
	public List<EventParticipation> getEventParticipations(Long memberActivityId) {
		return memberActivityRepository.findEventParticipations(memberActivityId);
	}

	// 일반 구성원 활동 조회
	public MemberActivity getMemberSemesterActivity(Long memberActivityId) {
		return memberActivityRepository.findByIdAndMemberType(memberActivityId, MemberType.SEMESTER)
			.orElseThrow(() -> new MemberException(NOT_FOUND_MEMBER_SEMESTER_ACTIVITY));
	}

	// 행사 참여 기록을 포함한 일반 구성원 활동 조회
	public MemberActivity getMemberSemesterActivityWithParticipations(Long memberActivityId) {
		return memberActivityRepository.findSemesterActivityWithParticipations(memberActivityId)
			.orElseThrow(() -> new MemberException(NOT_FOUND_MEMBER_SEMESTER_ACTIVITY));
	}

	// 일반 구성원 행사 참여 상태 수정
	@Audit(domain = ChangeHistoryDomain.MEMBER, action = ChangeActionType.UPDATE, targetId = "#memberActivity.memberId")
	public void editEventParticipation(MemberActivity memberActivity, Long semesterEventId, ParticipationStatus participationStatus) {
		if (participationStatus == null) {
			memberActivity.unassignEventParticipation(semesterEventId);
			return;
		}
		memberActivity.assignEventParticipation(semesterEventId, participationStatus);
	}

	// 일반 구성원 활동정보 수정
	public Long editMemberSemesterActivity(MemberActivity memberActivity, EditMemberActivityCommand activityCommand,
		EditMemberSemesterCommand semesterCommand, ActivityStatus activityStatus) {
		if (semesterCommand.semesterId() != null
			&& !memberActivity.getMemberSemester().isSameSemester(semesterCommand.semesterId())) {
			validateDuplicateSemesterActivity(memberActivity.getMemberId(), semesterCommand.semesterId());
		}

		memberActivity.updateSemesterActivity(
			activityCommand.jobFamily(),
			activityCommand.careerDetails(),
			activityCommand.recruitTypeDetail(),
			activityCommand.experiencePeriod(),
			activityCommand.memo(),
			semesterCommand.activityCertNumber(),
			semesterCommand.firstReview(),
			semesterCommand.secondReview()
		);
		if (semesterCommand.semesterId() != null) {
			memberActivity.changeSemester(semesterCommand.semesterId());
			memberActivity.changeTeam(semesterCommand.teamId());
		} else if (semesterCommand.teamId() != null) {
			memberActivity.changeTeam(semesterCommand.teamId());
		}
		if (activityStatus != null) editActivityStatus(memberActivity, activityStatus);
		return memberActivity.getMemberId();
	}

	// 메이커스팀 구성원 목록 조회
	public MemberPageResult<MemberMakersListProjection> getMemberMakersList(MemberMakersListRequest request) {
		List<MemberMakersListProjection> projections = memberActivityRepository.findMemberMakersList(request.cursor(), request.getSizeOrDefault()+1);
		long count = memberActivityRepository.countMemberMakersList();
		return MemberPageResult.of(projections, count);
	}

	// 운영 서포터즈 구성원 목록 조회
	public MemberPageResult<MemberSupportersListProjection> getMemberSupportersList(MemberSupportersListRequest request) {
		List<MemberSupportersListProjection> projections = memberActivityRepository.findMemberSupportersList(
			request.cursor(),
			request.getSizeOrDefault() + 1
		);
		long count = memberActivityRepository.countMemberSupportersList();
		return MemberPageResult.of(projections, count);
	}

	public MemberActivity getMemberMakersActivity(Long memberActivityId) {
		return memberActivityRepository.findByIdAndMemberType(memberActivityId, MemberType.MAKERS)
			.orElseThrow(() -> new MemberException(NOT_FOUND_MEMBER_MAKERS_ACTIVITY));
	}

	// 운영 서포터즈 구성원 활동 조회
	public MemberActivity getMemberSupportersActivity(Long memberActivityId) {
		return memberActivityRepository.findByIdAndMemberType(memberActivityId, MemberType.SUPPORTERS)
			.orElseThrow(() -> new MemberException(NOT_FOUND_MEMBER_SUPPORTERS_ACTIVITY));
	}

	// 메이커스팀 구성원 상세 조회
	public MemberMakersDetailProjection getMemberMakersDetail(Long memberActivityId) {
		return memberActivityRepository.findMemberMakersDetail(memberActivityId)
			.orElseThrow(() -> new MemberException(NOT_FOUND_MEMBER));
	}

	// 메이커스팀 구성원 활동정보 편집
	public Long editMemberMakersActivity(Long memberActivityId, EditMemberActivityCommand activityCommand,
		EditMemberMakersCommand makersCommand, ActivityStatus activityStatus) {
		MemberActivity memberActivity = getMemberMakersActivity(memberActivityId);
		memberActivity.updateMakersActivity(
			activityCommand.jobFamily(),
			activityCommand.careerDetails(),
			activityCommand.recruitTypeDetail(),
			activityCommand.experiencePeriod(),
			activityCommand.memo(),
			makersCommand.makersTeam(),
			makersCommand.mentoringAvailability(),
			makersCommand.projectSupplementAvailability(),
			makersCommand.speakerAvailability(),
			makersCommand.careerLevel(),
			makersCommand.skills(),
			makersCommand.company(),
			makersCommand.expertTopics(),
			makersCommand.activityCertNumber()
		);
		if (activityStatus != null) {
			editActivityStatus(memberActivity, activityStatus);
		}
		return memberActivity.getMemberId();
	}

	// 운영 서포터즈 구성원 활동정보 편집
	public Long editMemberSupportersActivity(Long memberActivityId, EditMemberSupportersActivityCommand activityCommand,
		String activityCertNumber, ActivityStatus activityStatus) {
		MemberActivity memberActivity = getMemberSupportersActivity(memberActivityId);
		memberActivity.updateSupportersActivity(
			activityCommand.jobFamily(),
			activityCommand.recruitTypeDetail(),
			activityCommand.startDate(),
			activityCommand.endDate(),
			activityCommand.memo(),
			activityCertNumber
		);
		if (activityStatus != null) {
			editActivityStatus(memberActivity, activityStatus);
		}
		return memberActivity.getMemberId();
	}

	// 구성원 유형별 활동 상태 편집
	private void editActivityStatus(MemberActivity memberActivity, ActivityStatus activityStatus) {
		if (memberActivity.isSameActivityStatus(activityStatus)) {
			return;
		}
		if (!activityStatus.isAvailableFor(memberActivity.getMemberType())) {
			throw new MemberException(INVALID_ACTIVITY_STATUS);
		}

		switch (activityStatus) {
			case ACTIVE -> {
				if (memberActivity.getMemberType() != MemberType.SEMESTER) {
					validateDuplicateActiveActivity(memberActivity);
				}
				memberActivity.activate();
			}
			case COMPLETED -> memberActivity.complete();
			case WITHDRAWN -> memberActivity.withdraw();
			case ENDED -> memberActivity.end();
			case DROPOUT -> memberActivity.dropOut();
		}
	}

	// 구성원 유형별 활성 활동 중복 검증
	private void validateDuplicateActiveActivity(MemberActivity memberActivity) {
		switch (memberActivity.getMemberType()) {
			case MAKERS -> validateDuplicateActiveMakersActivity(memberActivity.getMemberId());
			case SUPPORTERS -> validateDuplicateActiveSupportersActivity(memberActivity.getMemberId());
			default -> throw new MemberException(INVALID_MEMBER_TYPE);
		}
	}

	// 구성원 유형에 맞는 활동 단건 삭제
	public Long deleteMemberActivity(Long memberActivityId, MemberType memberType) {
		MemberActivity memberActivity = memberActivityRepository.findByIdAndMemberType(memberActivityId, memberType)
			.orElseThrow(() -> new MemberException(getNotFoundActivityErrorCode(memberType)));
		// 연관 활동 이력 보존을 위한 소프트 삭제
		memberActivity.delete();
		return memberActivity.getMemberId();
	}

	// 중복과 유형을 검증한 뒤 존재하는 활동만 소프트 삭제
	public DeleteMembersResult deleteMemberActivities(List<Long> memberActivityIds, MemberType memberType) {
		if (new HashSet<>(memberActivityIds).size() != memberActivityIds.size()) {
			throw new MemberException(DUPLICATE_MEMBER_ACTIVITY_ID);
		}
		List<MemberActivity> memberActivities = memberActivityRepository.findAllById(memberActivityIds);
		memberActivities.stream().filter(activity -> activity.getMemberType() != memberType).findFirst()
			.ifPresent(activity -> {
				log.warn("구성원 활동 일괄 삭제 유형 불일치: memberActivityId={}, requestCount={}",
					activity.getId(), memberActivityIds.size());
				throw new MemberException(INVALID_MEMBER_TYPE);
			});
		Set<Long> memberIds = memberActivities.stream()
			.map(MemberActivity::getMemberId)
			.collect(Collectors.toCollection(LinkedHashSet::new));
		memberActivities.forEach(MemberActivity::delete);
		return new DeleteMembersResult(memberIds, memberActivities.size());
	}

	private MemberErrorCode getNotFoundActivityErrorCode(MemberType memberType) {
		return switch (memberType) {
			case SEMESTER -> NOT_FOUND_MEMBER_SEMESTER_ACTIVITY;
			case MAKERS -> NOT_FOUND_MEMBER_MAKERS_ACTIVITY;
			case SUPPORTERS -> NOT_FOUND_MEMBER_SUPPORTERS_ACTIVITY;
		};
	}

	// 운영 서포터즈 구성원 상세 조회
	public MemberSupportersDetailProjection getMemberSupportersDetail(Long memberActivityId) {
		return memberActivityRepository.findMemberSupportersDetail(memberActivityId)
			.orElseThrow(() -> new MemberException(NOT_FOUND_MEMBER));
	}

	/*
	유틸, 검증 함수
	 */

	// 동일 기수 일반 구성원 활동 중복 검증
	private void validateDuplicateSemesterActivity(Long memberId, Long semesterId) {
		if (memberActivityRepository.existsSemesterActivity(memberId, MemberType.SEMESTER, semesterId)) {
			throw new MemberException(ALREADY_EXIST_MEMBER_SEMESTER_ACTIVITY);
		}
	}

	// ACTIVE 상태인 메이커스팀 활동 존재 여부 검증(메이커스팀 활동은 반드시 1개만 활성 상태여야 함)
	private void validateDuplicateActiveMakersActivity(Long memberId) {
		if (memberActivityRepository.existsActiveMakersActivityByMemberId(memberId)) {
			throw new MemberException(ALREADY_EXIST_ACTIVE_MEMBER_MAKERS_ACTIVITY);
		}
	}

	// ACTIVE 상태인 운영 서포터즈 활동 존재 여부 검증
	private void validateDuplicateActiveSupportersActivity(Long memberId) {
		if (memberActivityRepository.existsActiveSupportersActivityByMemberId(memberId)) {
			throw new MemberException(ALREADY_EXIST_ACTIVE_MEMBER_SUPPORTERS_ACTIVITY);
		}
	}
}
