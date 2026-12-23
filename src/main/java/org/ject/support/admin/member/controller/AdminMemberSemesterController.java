package org.ject.support.admin.member.controller;

import java.util.List;

import org.ject.support.admin.member.dto.request.CreateMemberSemesterRequest;
import org.ject.support.admin.member.dto.request.DeleteMembersRequest;
import org.ject.support.admin.member.dto.request.EditEventParticipationRequest;
import org.ject.support.admin.member.dto.request.EditMemberSemesterRequest;
import org.ject.support.admin.member.dto.request.MemberSemesterSearchCondition;
import org.ject.support.admin.member.dto.response.SearchMemberSemesterResponse;
import org.ject.support.admin.member.dto.response.MemberSemesterResponse;
import org.ject.support.admin.member.dto.response.TeamResponse;
import org.ject.support.admin.member.service.AdminMemberSemesterUseCase;
import org.ject.support.common.response.CursorPageResponse;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/admin/members/semester")
@RequiredArgsConstructor
public class AdminMemberSemesterController implements AdminMemberSemesterApiSpec {

	private final AdminMemberSemesterUseCase adminMemberUsecase;

	// 일반 구성원 추가
	@Override
	@PostMapping
	public void createAdminMemberSemester(
		@RequestBody @Valid CreateMemberSemesterRequest request) {
		adminMemberUsecase.createMemberSemester(request);
	}

	// 일반 구성원 단건 조회
	@Override
	@GetMapping("/{memberActivityId}")
	public MemberSemesterResponse getMemberSemester(@PathVariable Long memberActivityId) {
		return adminMemberUsecase.getMemberSemester(memberActivityId);
	}

	// 일반 구성원 목록 조회
	@Override
	@GetMapping
	public CursorPageResponse<SearchMemberSemesterResponse> searchAdminMemberSemesterList(
		@ParameterObject @ModelAttribute @Valid MemberSemesterSearchCondition request) {
		return adminMemberUsecase.searchMemberSemester(request);
	}

	// 기수별 팀 목록 조회
	@Override
	@GetMapping("/teams")
	public List<TeamResponse> getTeams(@RequestParam @Positive Long semesterId) {
		return adminMemberUsecase.getTeams(semesterId);
	}

	// 일반 구성원 편집
	@Override
	@PutMapping("/{memberActivityId}")
	public void editAdminMemberSemester(@PathVariable Long memberActivityId, @RequestBody @Valid EditMemberSemesterRequest request) {
		adminMemberUsecase.editMemberSemester(memberActivityId, request);
	}

	// 일반 구성원 행사 참여 상태 수정
	@Override
	@PatchMapping("/{memberActivityId}/event-participation")
	public void editEventParticipation(@PathVariable Long memberActivityId, @RequestBody @Valid EditEventParticipationRequest request) {
		adminMemberUsecase.editEventParticipation(memberActivityId, request);
	}

	@Override
	@DeleteMapping("/{memberActivityId}")
	public void deleteAdminMemberSemester(@PathVariable Long memberActivityId) {
		adminMemberUsecase.deleteMemberSemester(memberActivityId);
	}

	@Override
	@DeleteMapping
	public int deleteAdminMemberSemesterList(@RequestBody @Valid DeleteMembersRequest request) {
		return adminMemberUsecase.deleteMemberSemesterList(request);
	}
}
