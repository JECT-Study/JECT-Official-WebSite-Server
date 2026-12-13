package org.ject.support.admin.member.service;

import org.ject.support.admin.member.dto.projection.MemberMakersDetailProjection;
import org.ject.support.admin.member.dto.projection.MemberMakersListProjection;
import org.ject.support.admin.member.dto.request.CreateMemberMakersRequest;
import org.ject.support.admin.member.dto.request.DeleteMembersRequest;
import org.ject.support.admin.member.dto.request.MemberMakersListRequest;
import org.ject.support.admin.member.dto.request.UpdateMemberMakersRequest;
import org.ject.support.admin.member.dto.response.MemberMakersDetailResponse;
import org.ject.support.admin.member.dto.response.MemberMakersListResponse;
import org.ject.support.admin.member.dto.result.DeleteMembersResult;
import org.ject.support.admin.member.dto.result.MemberPageResult;
import org.ject.support.common.response.CursorPageResponse;
import org.ject.support.common.audit.Audit;
import org.ject.support.domain.changehistory.domain.ChangeActionType;
import org.ject.support.domain.changehistory.domain.ChangeHistoryDomain;
import org.ject.support.domain.member.MemberType;
import org.ject.support.admin.member.dto.command.EditMemberActivityCommand;
import org.ject.support.admin.member.dto.command.EditMemberCommand;
import org.ject.support.admin.member.dto.command.EditMemberMakersCommand;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AdminMemberMakersUseCase {

	private final AdminMemberService adminMemberService;
	private final AdminMemberActivityService adminMemberActivityService;

	// 메이커스팀 구성원 추가
	@Transactional
	@Audit(domain = ChangeHistoryDomain.MEMBER, action = ChangeActionType.CREATE)
	public void createMemberMakers(CreateMemberMakersRequest request) {
		// email 기준 기존 Member 조회 또는 신규 생성
		Long memberId = adminMemberService.findOrCreateMember(request);

		// memberId 기준 MemberActivity와 MemberMakers 생성 및 저장
		adminMemberActivityService.createMemberMakersActivity(request, memberId);
	}

	// 메이커스팀 구성원 목록 조회(커서 기반 페이징)
	@Transactional(readOnly = true)
	public CursorPageResponse<MemberMakersListResponse> getMemberMakersList(MemberMakersListRequest request) {
		// 목록 조회
		MemberPageResult<MemberMakersListProjection> pageResult =
			adminMemberActivityService.getMemberMakersList(request);

		return pageResult.toCursorPageResponse(
			request.getSizeOrDefault(),
			MemberMakersListResponse::from,
			MemberMakersListProjection::memberActivityId
		);
	}

	// 메이커스팀 구성원 상세조회
	@Transactional(readOnly = true)
	public MemberMakersDetailResponse getMemberMakersDetail(Long memberActivityId) {
		MemberMakersDetailProjection projection = adminMemberActivityService.getMemberMakersDetail(memberActivityId);
		return MemberMakersDetailResponse.from(projection);
	}

	// 메이커스팀 구성원 정보 편집
	@Transactional
	@Audit(domain = ChangeHistoryDomain.MEMBER, action = ChangeActionType.UPDATE)
	public void editMemberMakers(Long memberActivityId, UpdateMemberMakersRequest request) {
		Long memberId = adminMemberActivityService.editMemberMakersActivity(
			memberActivityId,
			EditMemberActivityCommand.from(request),
			EditMemberMakersCommand.from(request),
			request.activityStatus()
		);
		adminMemberService.editMember(memberId, EditMemberCommand.from(request));
	}

	// 메이커스팀 구성원 단건 삭제
	@Transactional
	@Audit(domain = ChangeHistoryDomain.MEMBER, action = ChangeActionType.DELETE)
	public void deleteMemberMakers(Long memberActivityId) {
		Long memberId = adminMemberActivityService.deleteMemberActivity(memberActivityId, MemberType.MAKERS);
		adminMemberService.deleteMemberIfNoActivity(memberId);
	}

	// 메이커스팀 구성원 일괄 삭제
	@Transactional
	@Audit(domain = ChangeHistoryDomain.MEMBER, action = ChangeActionType.DELETE)
	public int deleteMemberMakersList(DeleteMembersRequest request) {
		DeleteMembersResult result = adminMemberActivityService.deleteMemberActivities(
			request.memberActivityIds(),
			MemberType.MAKERS
		);
		adminMemberService.deleteMembersIfNoActivity(result.memberIds());
		return result.deletedCount();
	}

}
