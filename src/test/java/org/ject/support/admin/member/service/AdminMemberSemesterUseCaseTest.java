package org.ject.support.admin.member.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.*;

import java.util.List;
import java.util.Set;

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
import org.ject.support.admin.member.dto.result.DeleteMembersResult;
import org.ject.support.admin.member.dto.result.MemberPageResult;
import org.ject.support.common.response.CursorPageResponse;
import org.ject.support.domain.member.ActivityStatus;
import org.ject.support.domain.member.CareerDetails;
import org.ject.support.domain.member.ExperiencePeriod;
import org.ject.support.domain.member.JobFamily;
import org.ject.support.domain.member.MemberType;
import org.ject.support.domain.member.ParticipationStatus;
import org.ject.support.domain.member.Region;
import org.ject.support.domain.member.entity.MemberActivity;
import org.ject.support.domain.member.entity.MemberSemester;
import org.ject.support.domain.member.entity.EventParticipation;
import org.ject.support.domain.member.exception.MemberErrorCode;
import org.ject.support.domain.member.exception.MemberException;
import org.ject.support.domain.recruit.domain.RecruitTypeDetail;
import org.ject.support.domain.recruit.domain.SemesterEvent;
import org.ject.support.domain.recruit.domain.SemesterEventType;
import org.ject.support.domain.recruit.exception.SemesterErrorCode;
import org.ject.support.domain.recruit.exception.SemesterException;
import org.ject.support.domain.recruit.service.SemesterInquiryUsecase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminMemberSemesterUseCaseTest {

	@Mock
	private AdminMemberService adminMemberService;

	@Mock
	private AdminMemberActivityService adminMemberActivityService;

	@Mock
	private AdminMemberTeamService adminMemberTeamService;

	@Mock
	private SemesterInquiryUsecase semesterInquiryUsecase;

	@InjectMocks
	private AdminMemberSemesterUseCase adminMemberSemesterUseCase;

	private CreateMemberSemesterRequest createMemberSemesterRequest() {
		return createMemberSemesterRequest(null);
	}

	private CreateMemberSemesterRequest createMemberSemesterRequest(Long teamId) {
		return new CreateMemberSemesterRequest(
			"김젝트",
			"jectkim@ject.kr",
			"01012345678",
			JobFamily.BE,
			RecruitTypeDetail.REGULAR,
			ActivityStatus.ACTIVE,
			CareerDetails.EMPLOYEE,
			1L,
			teamId,
			ExperiencePeriod.ONE_TO_TWO,
			"memo",
			List.of("HEALTHCARE", "FINTECH", "AI"),
			Region.SEOUL
		);
	}

	private MemberSemesterSearchCondition searchCondition(Integer size, Long semesterId, Long teamId) {
		return searchCondition(size, semesterId, teamId, null);
	}

	private MemberSemesterSearchCondition searchCondition(
		Integer size,
		Long semesterId,
		Long teamId,
		ActivityStatus status
	) {
		return new MemberSemesterSearchCondition(
			null,
			size,
			semesterId,
			null,
			null,
			null,
			teamId,
			status
		);
	}

	private SearchMemberSemesterProjection searchProjection(Long memberActivityId) {
		return new SearchMemberSemesterProjection(
			memberActivityId,
			"김젝트",
			JobFamily.BE,
			"01012345678",
			CareerDetails.EMPLOYEE,
			ExperiencePeriod.ONE_TO_TWO,
			ActivityStatus.ACTIVE,
			"목록 메모"
		);
	}

	@Test
	@DisplayName("일반 구성원의 활동정보를 수정한다")
	void 일반_구성원의_활동정보를_수정한다() {
		// given
		MemberActivity memberActivity = memberActivityWithSemester(1L);
		EditMemberSemesterRequest request = editMemberSemesterRequest(null, null);
		given(adminMemberActivityService.getMemberSemesterActivity(3L)).willReturn(memberActivity);
		given(adminMemberActivityService.editMemberSemesterActivity(
			memberActivity, EditMemberActivityCommand.from(request), EditMemberSemesterCommand.from(request),
			request.activityStatus())).willReturn(10L);

		// when
		adminMemberSemesterUseCase.editMemberSemester(3L, request);

		// then
		verify(adminMemberService).editMember(10L, EditMemberCommand.from(request));
	}

	@Test
	@DisplayName("기수를 변경하면 팀을 미지정 상태로 변경한다")
	void 기수를_변경하면_팀을_미지정_상태로_변경한다() {
		// given
		MemberActivity memberActivity = mock(MemberActivity.class);
		EditMemberSemesterRequest request = editMemberSemesterRequest(2L, null);
		given(adminMemberActivityService.getMemberSemesterActivity(3L)).willReturn(memberActivity);
		given(adminMemberActivityService.editMemberSemesterActivity(any(), any(), any(), any())).willReturn(10L);

		// when
		adminMemberSemesterUseCase.editMemberSemester(3L, request);

		// then
		verify(semesterInquiryUsecase).getSemester(2L);
		verifyNoInteractions(adminMemberTeamService);
		verify(adminMemberActivityService).editMemberSemesterActivity(
			memberActivity, EditMemberActivityCommand.from(request), EditMemberSemesterCommand.from(request),
			request.activityStatus());
	}

	@Test
	@DisplayName("현재 기수에 속한 팀으로 변경한다")
	void 현재_기수에_속한_팀으로_변경한다() {
		// given
		MemberActivity memberActivity = memberActivityWithSemester(1L);
		EditMemberSemesterRequest request = editMemberSemesterRequest(null, 2L);
		given(adminMemberActivityService.getMemberSemesterActivity(3L)).willReturn(memberActivity);
		given(adminMemberTeamService.getTeamIdsBySemesterId(1L)).willReturn(List.of(2L));
		given(adminMemberActivityService.editMemberSemesterActivity(any(), any(), any(), any())).willReturn(10L);

		// when
		adminMemberSemesterUseCase.editMemberSemester(3L, request);

		// then
		verify(adminMemberActivityService).editMemberSemesterActivity(
			memberActivity, EditMemberActivityCommand.from(request), EditMemberSemesterCommand.from(request),
			request.activityStatus());
	}

	@Test
	@DisplayName("기수와 해당 기수에 속한 팀을 함께 변경한다")
	void 기수와_해당_기수에_속한_팀을_함께_변경한다() {
		// given
		MemberActivity memberActivity = mock(MemberActivity.class);
		EditMemberSemesterRequest request = editMemberSemesterRequest(2L, 4L);
		given(adminMemberActivityService.getMemberSemesterActivity(3L)).willReturn(memberActivity);
		given(adminMemberTeamService.getTeamIdsBySemesterId(2L)).willReturn(List.of(4L));
		given(adminMemberActivityService.editMemberSemesterActivity(any(), any(), any(), any())).willReturn(10L);

		// when
		adminMemberSemesterUseCase.editMemberSemester(3L, request);

		// then
		verify(semesterInquiryUsecase).getSemester(2L);
		verify(adminMemberActivityService).editMemberSemesterActivity(
			memberActivity, EditMemberActivityCommand.from(request), EditMemberSemesterCommand.from(request),
			request.activityStatus());
	}

	@Test
	@DisplayName("존재하지 않는 기수로 변경할 수 없다")
	void 존재하지_않는_기수로_변경할_수_없다() {
		// given
		MemberActivity memberActivity = mock(MemberActivity.class);
		EditMemberSemesterRequest request = editMemberSemesterRequest(99L, null);
		SemesterException exception = new SemesterException(SemesterErrorCode.NOT_FOUND_SEMESTER);
		given(adminMemberActivityService.getMemberSemesterActivity(3L)).willReturn(memberActivity);
		given(semesterInquiryUsecase.getSemester(99L)).willThrow(exception);

		// when
		Throwable throwable = catchThrowable(() -> adminMemberSemesterUseCase.editMemberSemester(3L, request));

		// then
		assertThat(throwable).isSameAs(exception);
		verify(adminMemberActivityService, never()).editMemberSemesterActivity(any(), any(), any(), any());
	}

	@Test
	@DisplayName("선택한 기수에 속하지 않은 팀으로 변경할 수 없다")
	void 선택한_기수에_속하지_않은_팀으로_변경할_수_없다() {
		// given
		MemberActivity memberActivity = mock(MemberActivity.class);
		EditMemberSemesterRequest request = editMemberSemesterRequest(2L, 4L);
		given(adminMemberActivityService.getMemberSemesterActivity(3L)).willReturn(memberActivity);
		given(adminMemberTeamService.getTeamIdsBySemesterId(2L)).willReturn(List.of(5L));

		// when
		Throwable throwable = catchThrowable(() -> adminMemberSemesterUseCase.editMemberSemester(3L, request));

		// then
		assertThat(throwable)
			.isInstanceOf(MemberException.class)
			.extracting("errorCode")
			.isEqualTo(MemberErrorCode.NOT_FOUND_TEAM_OF_SEMESTER);
		verify(adminMemberActivityService, never()).editMemberSemesterActivity(any(), any(), any(), any());
	}

	@Test
	@DisplayName("일반 구성원 활동정보 수정 중 오류가 발생하면 모든 활동정보를 유지한다")
	void 일반_구성원_활동정보_수정_중_오류가_발생하면_모든_활동정보를_유지한다() {
		// given
		MemberActivity memberActivity = memberActivityWithSemester(1L);
		EditMemberSemesterRequest request = editMemberSemesterRequest(null, null);
		given(adminMemberActivityService.getMemberSemesterActivity(3L)).willReturn(memberActivity);
		given(adminMemberActivityService.editMemberSemesterActivity(any(), any(), any(), any()))
			.willThrow(new IllegalStateException("활동정보 수정 실패"));

		// when
		Throwable throwable = catchThrowable(() -> adminMemberSemesterUseCase.editMemberSemester(3L, request));

		// then
		assertThat(throwable).hasMessage("활동정보 수정 실패");
		verifyNoInteractions(adminMemberService);
	}

	@Test
	@DisplayName("일반 구성원의 행사와 만족도 조사를 참여 상태와 함께 구분해 조회한다")
	void 일반_구성원의_행사와_만족도_조사를_참여_상태와_함께_구분해_조회한다() {
		// given
		MemberSemesterProjection projection = memberSemesterProjection(2L);
		SemesterEvent event = semesterEvent(10L, SemesterEventType.EVENT, "온보딩");
		SemesterEvent survey = semesterEvent(20L, SemesterEventType.SURVEY, "만족도 조사");
		EventParticipation participation = EventParticipation.create(10L, ParticipationStatus.ATTENDED);
		given(adminMemberActivityService.getMemberSemester(1L)).willReturn(projection);
		given(semesterInquiryUsecase.getSemesterEvents(2L)).willReturn(List.of(event, survey));
		given(adminMemberActivityService.getEventParticipations(1L)).willReturn(List.of(participation));

		// when
		MemberSemesterResponse response = adminMemberSemesterUseCase.getMemberSemester(1L);

		// then
		assertThat(response.events()).singleElement().satisfies(result -> {
			assertThat(result.semesterEventId()).isEqualTo(10L);
			assertThat(result.participationStatus()).isEqualTo(ParticipationStatus.ATTENDED);
		});
		assertThat(response.surveys()).singleElement().satisfies(result -> {
			assertThat(result.semesterEventId()).isEqualTo(20L);
			assertThat(result.participationStatus()).isNull();
		});
	}

	@Test
	@DisplayName("참여 이력이 없는 행사는 미지정 상태로 조회한다")
	void 참여_이력이_없는_행사는_미지정_상태로_조회한다() {
		// given
		MemberSemesterProjection projection = memberSemesterProjection(2L);
		SemesterEvent event = semesterEvent(10L, SemesterEventType.EVENT, "온보딩");
		given(adminMemberActivityService.getMemberSemester(1L)).willReturn(projection);
		given(semesterInquiryUsecase.getSemesterEvents(2L)).willReturn(List.of(event));
		given(adminMemberActivityService.getEventParticipations(1L)).willReturn(List.of());

		// when
		MemberSemesterResponse response = adminMemberSemesterUseCase.getMemberSemester(1L);

		// then
		assertThat(response.events()).singleElement()
			.extracting("participationStatus")
			.isNull();
	}

	@Test
	@DisplayName("팀이 없는 일반 구성원은 팀 정보 없이 조회한다")
	void 팀이_없는_일반_구성원은_팀_정보_없이_조회한다() {
		// given
		MemberSemesterProjection projection = memberSemesterProjection(null);
		given(adminMemberActivityService.getMemberSemester(1L)).willReturn(projection);
		given(semesterInquiryUsecase.getSemesterEvents(2L)).willReturn(List.of());
		given(adminMemberActivityService.getEventParticipations(1L)).willReturn(List.of());

		// when
		MemberSemesterResponse response = adminMemberSemesterUseCase.getMemberSemester(1L);

		// then
		assertThat(response.team()).isNull();
	}

	private MemberSemesterProjection memberSemesterProjection(Long teamId) {
		return new MemberSemesterProjection(
			1L, "김젝트", "ject@ject.kr", "01012345678", Region.SEOUL, List.of("커머스"),
			JobFamily.BE, RecruitTypeDetail.REGULAR, CareerDetails.EMPLOYEE, ActivityStatus.ACTIVE,
			ExperiencePeriod.ONE_TO_TWO, "memo", 2L, "2기", teamId, teamId == null ? null : "1팀",
			null, null, null
		);
	}

	private SemesterEvent semesterEvent(Long id, SemesterEventType type, String name) {
		SemesterEvent semesterEvent = mock(SemesterEvent.class);
		given(semesterEvent.getId()).willReturn(id);
		given(semesterEvent.getType()).willReturn(type);
		given(semesterEvent.getName()).willReturn(name);
		return semesterEvent;
	}

	@ParameterizedTest
	@CsvSource({"EVENT, ATTENDED", "EVENT, ABSENT", "SURVEY, PARTICIPATED", "SURVEY, NOT_PARTICIPATED"})
	@DisplayName("일반 구성원이 속한 기수의 행사 참여 상태를 수정한다")
	void 일반_구성원이_속한_기수의_행사_참여_상태를_수정한다(SemesterEventType type, ParticipationStatus status) {
		// given
		MemberActivity memberActivity = memberActivityWithSemester(1L);
		EditEventParticipationRequest request = new EditEventParticipationRequest(2L, status);
		given(adminMemberActivityService.getMemberSemesterActivityWithParticipations(3L)).willReturn(memberActivity);

		given(semesterInquiryUsecase.validateSemesterEvent(1L, 2L))
			.willReturn(SemesterEvent.create(1L, type, "행사"));

		// when
		adminMemberSemesterUseCase.editEventParticipation(3L, request);

		// then
		verify(semesterInquiryUsecase).validateSemesterEvent(1L, request.semesterEventId());
		verify(adminMemberActivityService).editEventParticipation(
			memberActivity, request.semesterEventId(), request.participationStatus());
	}

	@ParameterizedTest
	@CsvSource({"EVENT, PARTICIPATED", "EVENT, NOT_PARTICIPATED", "SURVEY, ATTENDED", "SURVEY, ABSENT"})
	@DisplayName("행사 유형에 맞지 않는 참여 상태는 지정할 수 없다")
	void 행사_유형에_맞지_않는_참여_상태는_지정할_수_없다(SemesterEventType type, ParticipationStatus status) {
		// given
		MemberActivity memberActivity = memberActivityWithSemester(1L);
		given(adminMemberActivityService.getMemberSemesterActivityWithParticipations(3L)).willReturn(memberActivity);
		given(semesterInquiryUsecase.validateSemesterEvent(1L, 2L)).willReturn(SemesterEvent.create(1L, type, "행사"));

		// when
		Throwable throwable = catchThrowable(() -> adminMemberSemesterUseCase.editEventParticipation(
			3L, new EditEventParticipationRequest(2L, status)));

		// then
		assertThat(throwable).isInstanceOf(MemberException.class)
			.extracting("errorCode").isEqualTo(MemberErrorCode.INVALID_EVENT_PARTICIPATION_STATUS);
		verify(adminMemberActivityService, never()).editEventParticipation(any(), any(), any());
	}

	@Test
	@DisplayName("참여 상태를 비우면 유형과 관계없이 미지정 처리한다")
	void 참여_상태를_비우면_유형과_관계없이_미지정_처리한다() {
		// given
		MemberActivity memberActivity = memberActivityWithSemester(1L);
		given(adminMemberActivityService.getMemberSemesterActivityWithParticipations(3L)).willReturn(memberActivity);
		given(semesterInquiryUsecase.validateSemesterEvent(1L, 2L))
			.willReturn(SemesterEvent.create(1L, SemesterEventType.SURVEY, "만족도 조사"));

		// when
		adminMemberSemesterUseCase.editEventParticipation(3L, new EditEventParticipationRequest(2L, null));

		// then
		verify(adminMemberActivityService).editEventParticipation(memberActivity, 2L, null);
	}

	@Test
	@DisplayName("존재하지 않는 기수별 행사의 참여 상태는 수정할 수 없다")
	void 존재하지_않는_기수별_행사의_참여_상태는_수정할_수_없다() {
		// given
		MemberActivity memberActivity = memberActivityWithSemester(1L);
		EditEventParticipationRequest request = new EditEventParticipationRequest(99L, ParticipationStatus.ATTENDED);
		SemesterException exception = new SemesterException(SemesterErrorCode.NOT_FOUND_SEMESTER_EVENT);
		given(adminMemberActivityService.getMemberSemesterActivityWithParticipations(3L)).willReturn(memberActivity);
		willThrow(exception).given(semesterInquiryUsecase).validateSemesterEvent(1L, request.semesterEventId());

		// when
		Throwable throwable = catchThrowable(() -> adminMemberSemesterUseCase.editEventParticipation(3L, request));

		// then
		assertThat(throwable).isSameAs(exception);
		verify(adminMemberActivityService, never()).editEventParticipation(any(), any(), any());
	}

	@Test
	@DisplayName("다른 기수의 행사 참여 상태는 수정할 수 없다")
	void 다른_기수의_행사_참여_상태는_수정할_수_없다() {
		// given
		MemberActivity memberActivity = memberActivityWithSemester(1L);
		EditEventParticipationRequest request = new EditEventParticipationRequest(2L, ParticipationStatus.ABSENT);
		SemesterException exception = new SemesterException(SemesterErrorCode.NOT_FOUND_SEMESTER_EVENT);
		given(adminMemberActivityService.getMemberSemesterActivityWithParticipations(3L)).willReturn(memberActivity);
		willThrow(exception).given(semesterInquiryUsecase).validateSemesterEvent(1L, request.semesterEventId());

		// when
		Throwable throwable = catchThrowable(() -> adminMemberSemesterUseCase.editEventParticipation(3L, request));

		// then
		assertThat(throwable).isSameAs(exception);
		verify(adminMemberActivityService, never()).editEventParticipation(any(), any(), any());
	}

	@Test
	@DisplayName("존재하지 않는 일반 구성원의 행사 참여 상태는 수정할 수 없다")
	void 존재하지_않는_일반_구성원의_행사_참여_상태는_수정할_수_없다() {
		// given
		EditEventParticipationRequest request = new EditEventParticipationRequest(2L, ParticipationStatus.ATTENDED);
		MemberException exception = new MemberException(MemberErrorCode.NOT_FOUND_MEMBER_SEMESTER_ACTIVITY);
		given(adminMemberActivityService.getMemberSemesterActivityWithParticipations(3L)).willThrow(exception);

		// when
		Throwable throwable = catchThrowable(() -> adminMemberSemesterUseCase.editEventParticipation(3L, request));

		// then
		assertThat(throwable).isSameAs(exception);
		verifyNoInteractions(semesterInquiryUsecase);
	}

	private MemberActivity memberActivityWithSemester(Long semesterId) {
		MemberActivity memberActivity = mock(MemberActivity.class);
		MemberSemester memberSemester = mock(MemberSemester.class);
		given(memberActivity.getMemberSemester()).willReturn(memberSemester);
		given(memberSemester.getSemesterId()).willReturn(semesterId);
		return memberActivity;
	}

	private EditMemberSemesterRequest editMemberSemesterRequest(Long semesterId, Long teamId) {
		return new EditMemberSemesterRequest(
			"수정구성원", null, null, JobFamily.FE, RecruitTypeDetail.REFILL, ActivityStatus.COMPLETED,
			CareerDetails.JOB_SEEKER, semesterId, teamId, ExperiencePeriod.THREE_TO_FOUR, "수정된 활동정보",
			List.of("커머스", "핀테크"), Region.BUSAN, "SEMESTER-EDIT", "https://review/1", null
		);
	}

	/**
	 * 일반 구성원 추가 테스트
	 */
	@Test
	@DisplayName("일반 구성원을 생성한다")
	void 일반_구성원을_생성한다() {
	    // given
		CreateMemberSemesterRequest request = createMemberSemesterRequest();
		Long memberId = 1L;

		given(adminMemberService.findOrCreateMember(request)).willReturn(memberId);

	    // when
		adminMemberSemesterUseCase.createMemberSemester(request);

	    // then
		verify(semesterInquiryUsecase).getSemester(request.semesterId());
		verifyNoInteractions(adminMemberTeamService);
		verify(adminMemberService).findOrCreateMember(request);
		verify(adminMemberActivityService).createMemberSemesterActivity(request, memberId);
	}

	@Test
	@DisplayName("기수와 팀 검증을 통과하면 일반 구성원을 생성한다")
	void 기수와_팀_검증을_통과하면_일반_구성원을_생성한다() {
		// given
		CreateMemberSemesterRequest request = createMemberSemesterRequest(2L);
		Long memberId = 1L;
		given(adminMemberTeamService.getTeamIdsBySemesterId(request.semesterId()))
			.willReturn(List.of(request.teamId()));
		given(adminMemberService.findOrCreateMember(request)).willReturn(memberId);

		// when
		adminMemberSemesterUseCase.createMemberSemester(request);

		// then
		verify(semesterInquiryUsecase).getSemester(request.semesterId());
		verify(adminMemberTeamService).getTeamIdsBySemesterId(request.semesterId());
		verify(adminMemberService).findOrCreateMember(request);
		verify(adminMemberActivityService).createMemberSemesterActivity(request, memberId);
	}

	@Test
	@DisplayName("해당 기수에 속하지 않은 팀을 선택하면 예외가 발생한다")
	void 해당_기수에_속하지_않은_팀을_선택하면_예외가_발생한다() {
		// given
		CreateMemberSemesterRequest request = createMemberSemesterRequest(4L);
		given(adminMemberTeamService.getTeamIdsBySemesterId(request.semesterId()))
			.willReturn(List.of(1L, 2L, 3L));

		// when
		Throwable throwable = catchThrowable(() -> adminMemberSemesterUseCase.createMemberSemester(request));

		// then
		assertThat(throwable)
			.isInstanceOf(MemberException.class)
			.extracting("errorCode")
			.isEqualTo(MemberErrorCode.NOT_FOUND_TEAM_OF_SEMESTER);
		verifyNoInteractions(adminMemberService);
		verifyNoInteractions(adminMemberActivityService);
	}

	@Test
	@DisplayName("존재하지 않는 기수로 구성원 생성을 시도하면 예외가 발생한다")
	void 존재하지_않는_기수로_구성원_생성을_시도하면_예외가_발생한다() {
	    // given
	    CreateMemberSemesterRequest request = createMemberSemesterRequest();
		SemesterException exception = new SemesterException(SemesterErrorCode.NOT_FOUND_SEMESTER);
	    given(semesterInquiryUsecase.getSemester(request.semesterId())).willThrow(exception);

	    // when
		Throwable throwable = catchThrowable(() -> adminMemberSemesterUseCase.createMemberSemester(request));

		// then
		assertThat(throwable).isSameAs(exception);
		verifyNoInteractions(adminMemberTeamService);
		verifyNoInteractions(adminMemberService);
		verifyNoInteractions(adminMemberActivityService);

	}

	/**
	 * 일반 구성원 목록 조회 테스트
	 */
	@Test
	@DisplayName("조회 결과가 size보다 많으면 다음 커서를 반환한다")
	void 조회_결과가_size보다_많으면_다음_커서를_반환한다() {
		// given
		MemberSemesterSearchCondition condition = searchCondition(2, null, null);
		MemberPageResult<SearchMemberSemesterProjection> pageResult = MemberPageResult.of(
			List.of(searchProjection(5L), searchProjection(4L), searchProjection(3L)),
			3L
		);
		given(adminMemberActivityService.searchMemberSemesterList(condition)).willReturn(pageResult);

		// when
		CursorPageResponse<SearchMemberSemesterResponse> response =
			adminMemberSemesterUseCase.searchMemberSemester(condition);

		// then
		assertThat(response.content()).hasSize(2);
		assertThat(response.hasNext()).isTrue();
		assertThat(response.nextCursor()).isEqualTo(4L);
		assertThat(response.totalCount()).isEqualTo(3L);
		verifyNoInteractions(semesterInquiryUsecase);
		verifyNoInteractions(adminMemberTeamService);
	}

	@Test
	@DisplayName("조회 결과가 size보다 적으면 다음 커서를 반환하지 않는다")
	void 조회_결과가_size보다_적으면_다음_커서를_반환하지_않는다() {
		// given
		MemberSemesterSearchCondition condition = searchCondition(3, null, null);
		MemberPageResult<SearchMemberSemesterProjection> pageResult = MemberPageResult.of(
			List.of(searchProjection(5L), searchProjection(4L)),
			2L
		);
		given(adminMemberActivityService.searchMemberSemesterList(condition)).willReturn(pageResult);

		// when
		CursorPageResponse<SearchMemberSemesterResponse> response =
			adminMemberSemesterUseCase.searchMemberSemester(condition);

		// then
		assertThat(response.content()).hasSize(2);
		assertThat(response.hasNext()).isFalse();
		assertThat(response.nextCursor()).isNull();
		assertThat(response.totalCount()).isEqualTo(2L);
	}

	@Test
	@DisplayName("조회 결과가 없으면 빈 응답을 반환한다")
	void 조회_결과가_없으면_빈_응답을_반환한다() {
		// given
		MemberSemesterSearchCondition condition = searchCondition(3, null, null);
		MemberPageResult<SearchMemberSemesterProjection> pageResult = MemberPageResult.of(List.of(), 0L);
		given(adminMemberActivityService.searchMemberSemesterList(condition)).willReturn(pageResult);

		// when
		CursorPageResponse<SearchMemberSemesterResponse> response =
			adminMemberSemesterUseCase.searchMemberSemester(condition);

		// then
		assertThat(response.content()).isEmpty();
		assertThat(response.hasNext()).isFalse();
		assertThat(response.nextCursor()).isNull();
		assertThat(response.totalCount()).isZero();
	}

	@Test
	@DisplayName("팀 필터만 있으면 예외가 발생한다")
	void 팀_필터만_있으면_예외가_발생한다() {
		// given
		MemberSemesterSearchCondition condition = searchCondition(3, null, 1L);

		// when
		Throwable throwable = catchThrowable(() -> adminMemberSemesterUseCase.searchMemberSemester(condition));

		// then
		assertThat(throwable)
			.isInstanceOf(MemberException.class)
			.extracting("errorCode")
			.isEqualTo(MemberErrorCode.REQUIRED_SEMESTER_FOR_TEAM_FILTER);
		verifyNoInteractions(adminMemberActivityService);
	}

	@Test
	@DisplayName("해당 기수에 없는 팀으로 조회하면 예외가 발생한다")
	void 해당_기수에_없는_팀으로_조회하면_예외가_발생한다() {
		// given
		MemberSemesterSearchCondition condition = searchCondition(3, 1L, 9L);
		given(adminMemberTeamService.getTeamIdsBySemesterId(condition.semesterId()))
			.willReturn(List.of(1L, 2L, 3L));

		// when
		Throwable throwable = catchThrowable(() -> adminMemberSemesterUseCase.searchMemberSemester(condition));

		// then
		assertThat(throwable)
			.isInstanceOf(MemberException.class)
			.extracting("errorCode")
			.isEqualTo(MemberErrorCode.NOT_FOUND_TEAM_OF_SEMESTER);
		verify(semesterInquiryUsecase).getSemester(condition.semesterId());
		verifyNoInteractions(adminMemberActivityService);
	}

	@Test
	@DisplayName("일반 구성원에서 사용할 수 없는 활동 상태로 조회하면 예외가 발생한다")
	void 일반_구성원에서_사용할_수_없는_활동_상태로_조회하면_예외가_발생한다() {
		// given
		MemberSemesterSearchCondition condition = searchCondition(3, null, null, ActivityStatus.DROPOUT);

		// when
		Throwable throwable = catchThrowable(() -> adminMemberSemesterUseCase.searchMemberSemester(condition));

		// then
		assertThat(throwable)
			.isInstanceOf(MemberException.class)
			.extracting("errorCode")
			.isEqualTo(MemberErrorCode.INVALID_ACTIVITY_STATUS);
		verifyNoInteractions(adminMemberActivityService);
	}

	@Test
	@DisplayName("일반 구성원에서 탈퇴 상태로 목록을 조회한다")
	void 일반_구성원에서_탈퇴_상태로_목록을_조회한다() {
		// given
		MemberSemesterSearchCondition condition = searchCondition(3, null, null, ActivityStatus.WITHDRAWN);
		MemberPageResult<SearchMemberSemesterProjection> pageResult = MemberPageResult.of(List.of(), 0L);
		given(adminMemberActivityService.searchMemberSemesterList(condition)).willReturn(pageResult);

		// when
		CursorPageResponse<SearchMemberSemesterResponse> response =
			adminMemberSemesterUseCase.searchMemberSemester(condition);

		// then
		assertThat(response.content()).isEmpty();
		verify(adminMemberActivityService).searchMemberSemesterList(condition);
	}

	@Test
	@DisplayName("일반 구성원 활동을 삭제하고 남은 활동이 없으면 구성원도 삭제한다")
	void 일반_구성원_활동을_삭제하고_남은_활동이_없으면_구성원도_삭제한다() {
		// given
		Long memberActivityId = 1L;
		Long memberId = 10L;
		given(adminMemberActivityService.deleteMemberActivity(memberActivityId, MemberType.SEMESTER))
			.willReturn(memberId);

		// when
		adminMemberSemesterUseCase.deleteMemberSemester(memberActivityId);

		// then
		verify(adminMemberService).deleteMemberIfNoActivity(memberId);
	}

	@Test
	@DisplayName("선택한 일반 구성원을 모두 삭제한다")
	void 선택한_일반_구성원을_모두_삭제한다() {
		// given
		DeleteMembersRequest request = new DeleteMembersRequest(List.of(1L, 2L));
		Set<Long> memberIds = Set.of(10L, 20L);
		given(adminMemberActivityService.deleteMemberActivities(request.memberActivityIds(), MemberType.SEMESTER))
			.willReturn(new DeleteMembersResult(memberIds, 2));

		// when
		int deletedCount = adminMemberSemesterUseCase.deleteMemberSemesterList(request);
		assertThat(deletedCount).isEqualTo(2);

		// then
		verify(adminMemberService).deleteMembersIfNoActivity(memberIds);
	}
}
