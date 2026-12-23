package org.ject.support.admin.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.ject.support.domain.member.fixture.MakersActivityFixture.makersActivity;
import static org.ject.support.domain.member.fixture.MemberFixture.member;
import static org.ject.support.domain.member.fixture.SemesterActivityFixture.semesterActivity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.persistence.EntityManager;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.ject.support.admin.member.dto.request.CreateMemberSemesterRequest;
import org.ject.support.admin.member.dto.request.DeleteMembersRequest;
import org.ject.support.admin.member.dto.request.EditEventParticipationRequest;
import org.ject.support.admin.member.dto.request.EditMemberSemesterRequest;
import org.ject.support.domain.member.ActivityStatus;
import org.ject.support.domain.member.CareerDetails;
import org.ject.support.domain.member.ExperiencePeriod;
import org.ject.support.domain.member.JobFamily;
import org.ject.support.domain.member.MemberType;
import org.ject.support.domain.member.ParticipationStatus;
import org.ject.support.domain.member.Region;
import org.ject.support.domain.member.entity.Member;
import org.ject.support.domain.member.entity.MemberActivity;
import org.ject.support.domain.member.entity.Team;
import org.ject.support.domain.member.exception.MemberErrorCode;
import org.ject.support.domain.member.repository.MemberActivityRepository;
import org.ject.support.domain.member.repository.MemberRepository;
import org.ject.support.domain.member.repository.TeamRepository;
import org.ject.support.domain.recruit.domain.RecruitTypeDetail;
import org.ject.support.domain.recruit.domain.Semester;
import org.ject.support.domain.recruit.domain.SemesterEvent;
import org.ject.support.domain.recruit.domain.SemesterEventType;
import org.ject.support.domain.recruit.exception.SemesterErrorCode;
import org.ject.support.domain.recruit.repository.SemesterEventRepository;
import org.ject.support.domain.recruit.repository.SemesterRepository;
import org.ject.support.testconfig.AuthenticatedUser;
import org.ject.support.testconfig.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.cache.support.NullValue;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@AutoConfigureMockMvc
@Transactional
@AuthenticatedUser(isAdmin = true)
@TestPropertySource(properties = {"spring.data.redis.repositories.enabled=false"})
class AdminMemberSemesterControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private MemberActivityRepository memberActivityRepository;

	@Autowired
	private SemesterRepository semesterRepository;

	@Autowired
	private SemesterEventRepository semesterEventRepository;

	@Autowired
	private TeamRepository teamRepository;

	@Autowired
	private EntityManager entityManager;

	@Test
	@DisplayName("중복 구성원 활동 ID로 일괄 삭제할 수 없다")
	void 중복_구성원_활동_ID로_일괄_삭제할_수_없다() throws Exception {
		mockMvc.perform(delete("/admin/members/semester")
				.contentType(MediaType.APPLICATION_JSON).content("{\"memberActivityIds\":[1,1]}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.status").value(MemberErrorCode.DUPLICATE_MEMBER_ACTIVITY_ID.getCode()));
	}

	@Test
	@DisplayName("모든 삭제 대상이 없으면 삭제 개수 0을 반환한다")
	void 모든_삭제_대상이_없으면_삭제_개수_0을_반환한다() throws Exception {
		mockMvc.perform(delete("/admin/members/semester")
				.contentType(MediaType.APPLICATION_JSON).content("{\"memberActivityIds\":[9223372036854775807]}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data").value(0));
	}

	@Test
	@DisplayName("기수에 속한 팀 목록을 ID 순서로 조회한다")
	void 기수에_속한_팀_목록을_ID_순서로_조회한다() throws Exception {
		// given
		Semester semester = saveSemester();
		Team first = saveTeam(semester.getId(), "1팀");
		Team second = saveTeam(semester.getId(), "2팀");
		Semester other = saveSemester();
		saveTeam(other.getId(), "다른 기수 팀");

		// when & then
		mockMvc.perform(get("/admin/members/semester/teams").param("semesterId", semester.getId().toString()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(2)))
			.andExpect(jsonPath("$.data[0].teamId").value(first.getId()))
			.andExpect(jsonPath("$.data[0].teamName").value(first.getName()))
			.andExpect(jsonPath("$.data[1].teamId").value(second.getId()))
			.andExpect(jsonPath("$.data[1].teamName").value(second.getName()));
	}

	@Test
	@DisplayName("팀이 없는 기수는 빈 목록을 반환한다")
	void 팀이_없는_기수는_빈_목록을_반환한다() throws Exception {
		// given
		Semester semester = saveSemester();

		// when & then
		mockMvc.perform(get("/admin/members/semester/teams").param("semesterId", semester.getId().toString()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(0)));
	}

	@Test
	@DisplayName("존재하지 않는 기수의 팀은 조회할 수 없다")
	void 존재하지_않는_기수의_팀은_조회할_수_없다() throws Exception {
		// when & then
		mockMvc.perform(get("/admin/members/semester/teams").param("semesterId", Long.toString(Long.MAX_VALUE)))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.status").value(SemesterErrorCode.NOT_FOUND_SEMESTER.getCode()));
	}

	@Test
	@DisplayName("기수 ID가 없거나 양수가 아니면 팀 조회를 거부한다")
	void 기수_ID가_없거나_양수가_아니면_팀_조회를_거부한다() throws Exception {
		// when & then
		mockMvc.perform(get("/admin/members/semester/teams")).andExpect(status().isBadRequest());
		mockMvc.perform(get("/admin/members/semester/teams").param("semesterId", "0"))
			.andExpect(status().isBadRequest());
	}

	@Test
	@DisplayName("비고가 없는 일반 구성원도 목록에 포함한다")
	void 비고가_없는_일반_구성원도_목록에_포함한다() throws Exception {
		// given
		Semester semester = saveSemester();
		Member member = memberRepository.save(member().email(uniqueEmail("null-memo")).build());
		MemberActivity activity = memberActivityRepository.saveAndFlush(semesterActivity()
			.memberId(member.getId()).semesterId(semester.getId()).teamId(null).memo(null).build());

		// when & then
		mockMvc.perform(get("/admin/members/semester").param("semesterId", semester.getId().toString()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.content[0].memberActivityId").value(activity.getId()))
			.andExpect(jsonPath("$.data.content[0].memo").value(nullValue()));
	}

	@Test
	@DisplayName("일반 구성원의 상세정보와 기수별 행사 참여 상태를 조회한다")
	void 일반_구성원의_상세정보와_기수별_행사_참여_상태를_조회한다() throws Exception {
		// given
		Semester semester = saveSemester();
		Team team = saveTeam(semester.getId(), "상세조회팀");
		SemesterEvent event = semesterEventRepository.save(SemesterEvent.create(semester.getId(), SemesterEventType.EVENT, "온보딩"));
		SemesterEvent survey = semesterEventRepository.save(SemesterEvent.create(semester.getId(), SemesterEventType.SURVEY, "만족도 조사"));
		MemberActivity memberActivity = saveMemberSemesterActivity(
			uniqueEmail("detail"), semester.getId(), team.getId(), JobFamily.BE,
			RecruitTypeDetail.REGULAR, CareerDetails.EMPLOYEE, ExperiencePeriod.ONE_TO_TWO
		);
		memberActivity.assignEventParticipation(event.getId(), ParticipationStatus.ATTENDED);
		memberActivityRepository.flush();

		// when & then
		mockMvc.perform(get("/admin/members/semester/{memberActivityId}", memberActivity.getId()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("SUCCESS"))
			.andExpect(jsonPath("$.data.memberActivityId").value(memberActivity.getId()))
			.andExpect(jsonPath("$.data.semester.semesterId").value(semester.getId()))
			.andExpect(jsonPath("$.data.semester.semesterName").value(semester.getName()))
			.andExpect(jsonPath("$.data.team.teamId").value(team.getId()))
			.andExpect(jsonPath("$.data.team.teamName").value(team.getName()))
			.andExpect(jsonPath("$.data.events[0].semesterEventId").value(event.getId()))
			.andExpect(jsonPath("$.data.events[0].participationStatus").value("ATTENDED"))
			.andExpect(jsonPath("$.data.surveys[0].semesterEventId").value(survey.getId()))
			.andExpect(jsonPath("$.data.surveys[0].participationStatus").value(nullValue()));
	}

	@Test
	@DisplayName("존재하지 않는 일반 구성원은 조회할 수 없다")
	void 존재하지_않는_일반_구성원은_조회할_수_없다() throws Exception {
		mockMvc.perform(get("/admin/members/semester/{memberActivityId}", Long.MAX_VALUE))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.status").value(MemberErrorCode.NOT_FOUND_MEMBER_SEMESTER_ACTIVITY.getCode()));
	}

	@Test
	@DisplayName("일반 구성원을 추가한다")
	void 일반_구성원을_추가한다() throws Exception {
		// given
		Semester semester = saveSemester();
		Team team = saveTeam(semester.getId(), "1팀");
		String email = uniqueEmail("add");
		CreateMemberSemesterRequest request = createMemberSemesterRequest(email, semester.getId(), team.getId());

		// when
		mockMvc.perform(post("/admin/members/semester")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(request)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("SUCCESS"));

		// then
		Member member = memberRepository.findByEmail(email).orElseThrow();
		assertThat(member.getName()).isEqualTo(request.name());
		assertThat(member.getPhoneNumber()).isEqualTo(request.phoneNumber());
		assertThat(memberActivityRepository.existsSemesterActivity(
			member.getId(),
			MemberType.SEMESTER,
			semester.getId()
		)).isTrue();
		MemberActivity memberActivity = memberActivityRepository.findAll().stream()
			.filter(activity -> activity.getMemberId().equals(member.getId()))
			.findFirst()
			.orElseThrow();
		assertThat(memberActivity.getActivityStatus()).isEqualTo(request.activityStatus());
	}

	@Test
	@DisplayName("팀을 선택하지 않아도 일반 구성원을 추가한다")
	void 팀을_선택하지_않아도_일반_구성원을_추가한다() throws Exception {
		// given
		Semester semester = saveSemester();
		String email = uniqueEmail("noteam");
		CreateMemberSemesterRequest request = createMemberSemesterRequest(email, semester.getId(), null);

		// when
		mockMvc.perform(post("/admin/members/semester")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(request)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("SUCCESS"));

		// then
		Member member = memberRepository.findByEmail(email).orElseThrow();
		MemberActivity memberActivity = memberActivityRepository.findAll().stream()
			.filter(activity -> activity.getMemberId().equals(member.getId()))
			.findFirst()
			.orElseThrow();
		assertThat(memberActivity.getMemberSemester().getSemesterId()).isEqualTo(semester.getId());
		assertThat(memberActivity.getMemberSemester().getTeamId()).isNull();
	}

	@Test
	@DisplayName("필수값이 없으면 일반 구성원을 추가하지 않는다")
	void 필수값이_없으면_일반_구성원을_추가하지_않는다() throws Exception {
		// given
		Semester semester = saveSemester();
		CreateMemberSemesterRequest request = new CreateMemberSemesterRequest(
			null,
			uniqueEmail("invalid"),
			"01012345678",
			JobFamily.BE,
			RecruitTypeDetail.REGULAR,
			ActivityStatus.COMPLETED,
			CareerDetails.EMPLOYEE,
			semester.getId(),
			null,
			ExperiencePeriod.ONE_TO_TWO,
			"memo",
			List.of("HEALTHCARE"),
			Region.SEOUL
		);

		// when & then
		mockMvc.perform(post("/admin/members/semester")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(request)))
			.andExpect(status().isBadRequest());
	}

	@Test
	@DisplayName("일반 구성원 목록을 커서 기반으로 조회한다")
	void 일반_구성원_목록을_커서_기반으로_조회한다() throws Exception {
		// given
		Semester semester = saveSemester();
		MemberActivity first = saveMemberSemesterActivity(
			uniqueEmail("list1"),
			semester.getId(),
			null,
			JobFamily.BE,
			RecruitTypeDetail.REGULAR,
			CareerDetails.EMPLOYEE,
			ExperiencePeriod.ONE_TO_TWO
		);
		MemberActivity second = saveMemberSemesterActivity(
			uniqueEmail("list2"),
			semester.getId(),
			null,
			JobFamily.FE,
			RecruitTypeDetail.REGULAR,
			CareerDetails.STUDENT,
			ExperiencePeriod.NONE
		);
		MemberActivity third = saveMemberSemesterActivity(
			uniqueEmail("list3"),
			semester.getId(),
			null,
			JobFamily.PM,
			RecruitTypeDetail.NEW,
			CareerDetails.JOB_SEEKER,
			ExperiencePeriod.THREE_TO_FOUR
		);

		// when & then
		mockMvc.perform(get("/admin/members/semester")
				.param("size", "2"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("SUCCESS"))
			.andExpect(jsonPath("$.data.content", hasSize(2)))
			.andExpect(jsonPath("$.data.content[0].memberActivityId").value(third.getId()))
			.andExpect(jsonPath("$.data.content[1].memberActivityId").value(second.getId()))
			.andExpect(jsonPath("$.data.hasNext").value(true))
			.andExpect(jsonPath("$.data.nextCursor").value(second.getId()))
			.andExpect(jsonPath("$.data.totalCount").value(3));

		mockMvc.perform(get("/admin/members/semester")
				.param("cursor", String.valueOf(second.getId()))
				.param("size", "2"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.content", hasSize(1)))
			.andExpect(jsonPath("$.data.content[0].memberActivityId").value(first.getId()))
			.andExpect(jsonPath("$.data.hasNext").value(false))
			.andExpect(jsonPath("$.data.nextCursor").value(nullValue()))
			.andExpect(jsonPath("$.data.totalCount").value(3));
	}

	@Test
	@DisplayName("필터 조건으로 일반 구성원 목록을 조회한다")
	void 필터_조건으로_일반_구성원_목록을_조회한다() throws Exception {
		// given
		Semester semester = saveSemester();
		Team team = saveTeam(semester.getId(), "필터팀");
		MemberActivity matched = saveMemberSemesterActivity(
			uniqueEmail("match"),
			semester.getId(),
			team.getId(),
			JobFamily.BE,
			RecruitTypeDetail.REGULAR,
			CareerDetails.EMPLOYEE,
			ExperiencePeriod.ONE_TO_TWO
		);
		saveMemberSemesterActivity(
			uniqueEmail("other"),
			semester.getId(),
			team.getId(),
			JobFamily.FE,
			RecruitTypeDetail.REGULAR,
			CareerDetails.EMPLOYEE,
			ExperiencePeriod.ONE_TO_TWO
		);

		// when & then
		mockMvc.perform(get("/admin/members/semester")
				.param("size", "30")
				.param("semesterId", String.valueOf(semester.getId()))
				.param("jobFamily", "BE")
				.param("recruitTypeDetail", "REGULAR")
				.param("careerDetails", "EMPLOYEE")
				.param("teamId", String.valueOf(team.getId()))
				.param("activityStatus", ActivityStatus.ACTIVE.name()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("SUCCESS"))
			.andExpect(jsonPath("$.data.content", hasSize(1)))
			.andExpect(jsonPath("$.data.content[0].memberActivityId").value(matched.getId()))
			.andExpect(jsonPath("$.data.content[0].activityStatus").value(ActivityStatus.ACTIVE.name()))
			.andExpect(jsonPath("$.data.content[0].memo").value(matched.getMemo()))
			.andExpect(jsonPath("$.data.content[0].status").doesNotExist())
			.andExpect(jsonPath("$.data.totalCount").value(1));
	}

	@Test
	@DisplayName("조회 개수가 1개보다 작으면 일반 구성원 목록을 조회하지 않는다")
	void 조회_개수가_1개보다_작으면_일반_구성원_목록을_조회하지_않는다() throws Exception {
		// when & then
		mockMvc.perform(get("/admin/members/semester")
				.param("size", "0"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.status").value("GLOBAL-15"))
			.andExpect(jsonPath("$.data[0]").value("조회 개수는 1개 이상이어야 합니다."));
	}

	@Test
	@DisplayName("조회 개수가 100개보다 크면 일반 구성원 목록을 조회하지 않는다")
	void 조회_개수가_100개보다_크면_일반_구성원_목록을_조회하지_않는다() throws Exception {
		// when & then
		mockMvc.perform(get("/admin/members/semester")
				.param("size", "101"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.status").value("GLOBAL-15"))
			.andExpect(jsonPath("$.data[0]").value("조회 개수는 100개 이하여야 합니다."));
	}

	@Test
	@DisplayName("팀 필터만 있으면 일반 구성원 목록을 조회하지 않는다")
	void 팀_필터만_있으면_일반_구성원_목록을_조회하지_않는다() throws Exception {
		// when & then
		mockMvc.perform(get("/admin/members/semester")
				.param("teamId", "1"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.status").value(MemberErrorCode.REQUIRED_SEMESTER_FOR_TEAM_FILTER.getCode()));
	}

	@Test
	@DisplayName("잘못된 enum 값이면 일반 구성원 목록을 조회하지 않는다")
	void 잘못된_enum_값이면_일반_구성원_목록을_조회하지_않는다() throws Exception {
		// when & then
		mockMvc.perform(get("/admin/members/semester")
				.param("jobFamily", "WRONG"))
			.andExpect(status().isBadRequest());
	}

	@Test
	@DisplayName("일반 구성원에서 사용할 수 없는 활동 상태면 목록을 조회하지 않는다")
	void 일반_구성원에서_사용할_수_없는_활동_상태면_목록을_조회하지_않는다() throws Exception {
		// when & then
		mockMvc.perform(get("/admin/members/semester")
				.param("activityStatus", ActivityStatus.DROPOUT.name()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.status").value(MemberErrorCode.INVALID_ACTIVITY_STATUS.getCode()));
	}

	@Test
	@DisplayName("일반 구성원의 활동정보를 수정한다")
	void 일반_구성원의_활동정보를_수정한다() throws Exception {
		// given
		Semester semester = saveSemester();
		Team currentTeam = saveTeam(semester.getId(), "기존팀");
		Team changedTeam = saveTeam(semester.getId(), "변경팀");
		MemberActivity memberActivity = saveMemberSemesterActivity(
			uniqueEmail("edit"), semester.getId(), currentTeam.getId(), JobFamily.BE,
			RecruitTypeDetail.REGULAR, CareerDetails.EMPLOYEE, ExperiencePeriod.ONE_TO_TWO);
		EditMemberSemesterRequest request = editMemberSemesterRequest(semester.getId(), changedTeam.getId());

		// when
		mockMvc.perform(put("/admin/members/semester/{memberActivityId}", memberActivity.getId())
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(request)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("SUCCESS"));
		entityManager.flush();
		entityManager.clear();

		// then
		Member changedMember = memberRepository.findById(memberActivity.getMemberId()).orElseThrow();
		MemberActivity changedActivity = memberActivityRepository.findById(memberActivity.getId()).orElseThrow();
		assertThat(changedMember.getName()).isEqualTo(request.name());
		assertThat(changedMember.getRegion()).isEqualTo(request.region());
		assertThat(changedActivity.getJobFamily()).isEqualTo(request.jobFamily());
		assertThat(changedActivity.getActivityStatus()).isEqualTo(request.activityStatus());
		assertThat(changedActivity.getMemberSemester().getTeamId()).isEqualTo(changedTeam.getId());
		assertThat(changedActivity.getMemberSemester().getActivityCertNumber()).isEqualTo(request.activityCertNumber());
		mockMvc.perform(get("/admin/members/semester/{memberActivityId}", memberActivity.getId()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.activityCertNumber").value(request.activityCertNumber()))
			.andExpect(jsonPath("$.data.certNumber").doesNotExist());
	}

	@Test
	@DisplayName("존재하지 않는 일반 구성원의 활동정보는 수정할 수 없다")
	void 존재하지_않는_일반_구성원의_활동정보는_수정할_수_없다() throws Exception {
		EditMemberSemesterRequest request = editMemberSemesterRequest(1L, null);

		mockMvc.perform(put("/admin/members/semester/{memberActivityId}", Long.MAX_VALUE)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(request)))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.status").value(MemberErrorCode.NOT_FOUND_MEMBER_SEMESTER_ACTIVITY.getCode()));
	}

	@ParameterizedTest
	@CsvSource({"EVENT, ATTENDED", "EVENT, ABSENT", "SURVEY, PARTICIPATED", "SURVEY, NOT_PARTICIPATED"})
	@DisplayName("일반 구성원의 행사 참여 상태를 수정한다")
	void 일반_구성원의_행사_참여_상태를_수정한다(SemesterEventType type, ParticipationStatus status) throws Exception {
		// given
		Semester semester = saveSemester();
		MemberActivity memberActivity = saveMemberSemesterActivity(
			uniqueEmail("participation"), semester.getId(), null, JobFamily.BE,
			RecruitTypeDetail.REGULAR, CareerDetails.EMPLOYEE, ExperiencePeriod.ONE_TO_TWO);
		SemesterEvent semesterEvent = semesterEventRepository.save(
			SemesterEvent.create(semester.getId(), type, "행사")
		);
		EditEventParticipationRequest request = new EditEventParticipationRequest(
			semesterEvent.getId(), status);

		// when
		mockMvc.perform(patch("/admin/members/semester/{memberActivityId}/event-participation", memberActivity.getId())
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(request)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("SUCCESS"));
		entityManager.flush();
		entityManager.clear();

		// then
		MemberActivity result = memberActivityRepository.findSemesterActivityWithParticipations(memberActivity.getId())
			.orElseThrow();
		assertThat(result.getEventParticipations()).singleElement()
			.extracting("semesterEventId", "participationStatus")
			.containsExactly(semesterEvent.getId(), status);
	}

	@Test
	@DisplayName("다른 기수의 행사 참여 상태를 수정하면 실패한다")
	void 다른_기수의_행사_참여_상태를_수정하면_실패한다() throws Exception {
		// given
		Semester memberSemester = saveSemester();
		Semester eventSemester = saveSemester();
		MemberActivity memberActivity = saveMemberSemesterActivity(
			uniqueEmail("other-event"), memberSemester.getId(), null, JobFamily.BE,
			RecruitTypeDetail.REGULAR, CareerDetails.EMPLOYEE, ExperiencePeriod.ONE_TO_TWO);
		SemesterEvent semesterEvent = semesterEventRepository.save(
			SemesterEvent.create(eventSemester.getId(), SemesterEventType.EVENT, "다른 기수 행사")
		);
		EditEventParticipationRequest request = new EditEventParticipationRequest(
			semesterEvent.getId(), ParticipationStatus.ATTENDED);

		// when & then
		mockMvc.perform(patch("/admin/members/semester/{memberActivityId}/event-participation", memberActivity.getId())
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(request)))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.status").value(SemesterErrorCode.NOT_FOUND_SEMESTER_EVENT.getCode()));
	}

	@Test
	@DisplayName("일반 구성원을 삭제한다")
	void 일반_구성원을_삭제한다() throws Exception {
		// given
		Semester semester = saveSemester();
		MemberActivity memberActivity = saveMemberSemesterActivity(
			uniqueEmail("delete"),
			semester.getId(),
			null,
			JobFamily.BE,
			RecruitTypeDetail.REGULAR,
			CareerDetails.EMPLOYEE,
			ExperiencePeriod.ONE_TO_TWO
		);

		// when
		mockMvc.perform(delete("/admin/members/semester/{memberActivityId}", memberActivity.getId()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("SUCCESS"));
		entityManager.flush();
		entityManager.clear();

		// then
		assertThat(memberActivityRepository.findById(memberActivity.getId())).isEmpty();
		assertThat(memberRepository.findById(memberActivity.getMemberId())).isEmpty();
	}

	@Test
	@DisplayName("선택한 일반 구성원을 모두 삭제한다")
	void 선택한_일반_구성원을_모두_삭제한다() throws Exception {
		// given
		Semester semester = saveSemester();
		MemberActivity first = saveMemberSemesterActivity(
			uniqueEmail("bulk1"),
			semester.getId(),
			null,
			JobFamily.BE,
			RecruitTypeDetail.REGULAR,
			CareerDetails.EMPLOYEE,
			ExperiencePeriod.ONE_TO_TWO
		);
		MemberActivity second = saveMemberSemesterActivity(
			uniqueEmail("bulk2"),
			semester.getId(),
			null,
			JobFamily.FE,
			RecruitTypeDetail.REGULAR,
			CareerDetails.STUDENT,
			ExperiencePeriod.NONE
		);
		DeleteMembersRequest request = new DeleteMembersRequest(List.of(first.getId(), second.getId()));

		// when
		mockMvc.perform(delete("/admin/members/semester")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(request)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("SUCCESS"))
			.andExpect(jsonPath("$.data").value(2));

		// then
		assertThat(memberActivityRepository.findAllById(List.of(first.getId(), second.getId()))).isEmpty();
		assertThat(memberRepository.findAllById(List.of(first.getMemberId(), second.getMemberId()))).isEmpty();
		// 이미 삭제된 대상은 다시 삭제하지 않고 0 반환
		mockMvc.perform(delete("/admin/members/semester")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(request)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data").value(0));
	}

	@Test
	@DisplayName("일반 구성원이 아닌 구성원은 삭제할 수 없다")
	void 일반_구성원이_아닌_구성원은_삭제할_수_없다() throws Exception {
		// given
		Member member = memberRepository.save(member().email(uniqueEmail("invalid-type")).build());
		MemberActivity makers = memberActivityRepository.saveAndFlush(makersActivity().memberId(member.getId()).build());

		// when & then
		mockMvc.perform(delete("/admin/members/semester/{memberActivityId}", makers.getId()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.status").value(MemberErrorCode.NOT_FOUND_MEMBER_SEMESTER_ACTIVITY.getCode()));
		assertThat(memberActivityRepository.findById(makers.getId())).isPresent();
		assertThat(memberRepository.findById(member.getId())).isPresent();
	}

	@Test
	@DisplayName("삭제할 일반 구성원이 없으면 요청에 실패한다")
	void 삭제할_일반_구성원이_없으면_요청에_실패한다() throws Exception {
		mockMvc.perform(delete("/admin/members/semester")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"memberActivityIds\":[]}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.status").value("GLOBAL-15"));
	}

	private CreateMemberSemesterRequest createMemberSemesterRequest(String email, Long semesterId, Long teamId) {
		return new CreateMemberSemesterRequest(
			"김젝트",
			email,
			"01012345678",
			JobFamily.BE,
			RecruitTypeDetail.REGULAR,
			ActivityStatus.COMPLETED,
			CareerDetails.EMPLOYEE,
			semesterId,
			teamId,
			ExperiencePeriod.ONE_TO_TWO,
			"memo",
			List.of("HEALTHCARE", "FINTECH", "AI"),
			Region.SEOUL
		);
	}


	@ParameterizedTest
	@ValueSource(strings = {"name", "email", "phoneNumber"})
	@DisplayName("필수 개인정보가 null이면 구성원 수정을 거부한다")
	void 필수_개인정보가_null이면_구성원_수정을_거부한다(String field) throws Exception {
		// given
		ObjectNode request = objectMapper.valueToTree(editMemberSemesterRequest(1L, null));
		request.putNull(field);

		// when & then
		mockMvc.perform(put("/admin/members/semester/{memberActivityId}", 1L)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(request)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.status").value("GLOBAL-15"));
	}

	@Test
	@DisplayName("일반 구성원 선택값이 null이면 팀 소속과 기존 정보를 초기화한다")
	void 일반_구성원_선택값이_null이면_팀_소속과_기존_정보를_초기화한다() throws Exception {
		// given
		Semester semester = saveSemester();
		Team team = saveTeam(semester.getId(), "기존팀");
		MemberActivity activity = saveMemberSemesterActivity(uniqueEmail("clear"), semester.getId(), team.getId(),
			JobFamily.BE, RecruitTypeDetail.REGULAR, CareerDetails.EMPLOYEE, ExperiencePeriod.ONE_TO_TWO);
		ObjectNode request = objectMapper.valueToTree(editMemberSemesterRequest(semester.getId(), null));
		for (String field : List.of("teamId", "experiencePeriod", "memo", "interestedDomains", "region",
			"activityCertNumber", "firstReview", "secondReview")) {
			request.putNull(field);
		}

		// when
		mockMvc.perform(put("/admin/members/semester/{memberActivityId}", activity.getId())
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(request)))
			.andExpect(status().isOk());
		entityManager.flush();
		entityManager.clear();

		// then
		mockMvc.perform(get("/admin/members/semester/{memberActivityId}", activity.getId()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.region").value(nullValue()))
			.andExpect(jsonPath("$.data.interestedDomains").isEmpty())
			.andExpect(jsonPath("$.data.team").value(nullValue()))
			.andExpect(jsonPath("$.data.experiencePeriod").value(nullValue()))
			.andExpect(jsonPath("$.data.memo").value(nullValue()))
			.andExpect(jsonPath("$.data.activityCertNumber").value(nullValue()))
			.andExpect(jsonPath("$.data.firstReview").value(nullValue()))
			.andExpect(jsonPath("$.data.secondReview").value(nullValue()));
	}

	private EditMemberSemesterRequest editMemberSemesterRequest(Long semesterId, Long teamId) {
		return new EditMemberSemesterRequest(
			"수정구성원", uniqueEmail("edited"), "01012345678", JobFamily.FE, RecruitTypeDetail.REFILL, ActivityStatus.COMPLETED,
			CareerDetails.JOB_SEEKER, semesterId, teamId, ExperiencePeriod.THREE_TO_FOUR, "수정된 활동정보",
			List.of("커머스", "핀테크"), Region.BUSAN, "SEMESTER-EDIT", "https://review/1", null
		);
	}

	private Semester saveSemester() {
		return semesterRepository.save(Semester.builder()
			.name("테스트기수" + uniqueSuffix())
			.build());
	}

	private Team saveTeam(Long semesterId, String name) {
		return teamRepository.save(Team.builder()
			.name(name + uniqueSuffix())
			.semesterId(semesterId)
			.build());
	}

	private MemberActivity saveMemberSemesterActivity(
		String email,
		Long semesterId,
		Long teamId,
		JobFamily jobFamily,
		RecruitTypeDetail recruitTypeDetail,
		CareerDetails careerDetails,
		ExperiencePeriod experiencePeriod
	) {
		Member member = memberRepository.save(member()
			.email(email)
			.build());

		return memberActivityRepository.saveAndFlush(semesterActivity()
			.memberId(member.getId())
			.semesterId(semesterId)
			.teamId(teamId)
			.jobFamily(jobFamily)
			.recruitTypeDetail(recruitTypeDetail)
			.careerDetails(careerDetails)
			.experiencePeriod(experiencePeriod)
			.build());
	}

	private String uniqueEmail(String prefix) {
		return prefix + uniqueSuffix() + "@t.kr";
	}

	private String uniqueSuffix() {
		String suffix = String.valueOf(System.nanoTime());
		return suffix.substring(suffix.length() - 6);
	}
}
