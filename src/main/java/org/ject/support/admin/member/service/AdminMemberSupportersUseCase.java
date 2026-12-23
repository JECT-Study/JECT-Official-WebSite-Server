package org.ject.support.admin.member.service;

import org.ject.support.admin.member.dto.projection.MemberSupportersDetailProjection;
import org.ject.support.admin.member.dto.projection.MemberSupportersListProjection;
import org.ject.support.admin.member.dto.command.EditMemberCommand;
import org.ject.support.admin.member.dto.command.EditMemberSupportersActivityCommand;
import org.ject.support.admin.member.dto.request.CreateMemberSupportersRequest;
import org.ject.support.admin.member.dto.request.DeleteMembersRequest;
import org.ject.support.admin.member.dto.request.MemberSupportersListRequest;
import org.ject.support.admin.member.dto.request.UpdateMemberSupportersRequest;
import org.ject.support.admin.member.dto.response.MemberSupportersDetailResponse;
import org.ject.support.admin.member.dto.response.MemberSupportersListResponse;
import org.ject.support.admin.member.dto.result.DeleteMembersResult;
import org.ject.support.admin.member.dto.result.MemberPageResult;
import org.ject.support.common.response.CursorPageResponse;
import org.ject.support.common.audit.Audit;
import org.ject.support.domain.changehistory.domain.ChangeActionType;
import org.ject.support.domain.changehistory.domain.ChangeHistoryDomain;
import org.ject.support.domain.member.MemberType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AdminMemberSupportersUseCase {

	private final AdminMemberService adminMemberService;
	private final AdminMemberActivityService adminMemberActivityService;

	// 운영 서포터즈 구성원 추가
	@Transactional
	@Audit(domain = ChangeHistoryDomain.MEMBER, action = ChangeActionType.CREATE)
	public void createMemberSupporters(CreateMemberSupportersRequest request) {
		// TODO: ACTIVE 구성원 동시 등록 경쟁 조건 점검 및 해결 필요
		// email 기준 기존 Member 조회 또는 신규 생성
		Long memberId = adminMemberService.findOrCreateMember(request);

		// memberId 기준 MemberActivity와 MemberSupporters 생성 및 저장
		adminMemberActivityService.createMemberSupportersActivity(request, memberId);
	}

	// 운영 서포터즈 구성원 목록 조회(커서 기반 페이징)
	@Transactional(readOnly = true)
	public CursorPageResponse<MemberSupportersListResponse> getMemberSupportersList(MemberSupportersListRequest request) {
		MemberPageResult<MemberSupportersListProjection> pageResult =
			adminMemberActivityService.getMemberSupportersList(request);

		return pageResult.toCursorPageResponse(
			request.getSizeOrDefault(),
			MemberSupportersListResponse::from,
			MemberSupportersListProjection::memberActivityId
		);
	}

	// 운영 서포터즈 구성원 상세 조회
	@Transactional(readOnly = true)
	public MemberSupportersDetailResponse getMemberSupportersDetail(Long memberActivityId) {
		MemberSupportersDetailProjection projection = adminMemberActivityService.getMemberSupportersDetail(memberActivityId);
		return MemberSupportersDetailResponse.from(projection);
	}

	// 운영 서포터즈 구성원 정보 편집
	@Transactional
	@Audit(domain = ChangeHistoryDomain.MEMBER, action = ChangeActionType.UPDATE)
	public void editMemberSupporters(Long memberActivityId, UpdateMemberSupportersRequest request) {
		Long memberId = adminMemberActivityService.editMemberSupportersActivity(
			memberActivityId,
			EditMemberSupportersActivityCommand.from(request),
			request.activityCertNumber(),
			request.activityStatus()
		);
		adminMemberService.editMemberSupporters(memberId, EditMemberCommand.from(request));
	}

	// 운영 서포터즈 구성원 단건 삭제
	@Transactional
	@Audit(domain = ChangeHistoryDomain.MEMBER, action = ChangeActionType.DELETE)
	public void deleteMemberSupporters(Long memberActivityId) {
		Long memberId = adminMemberActivityService.deleteMemberActivity(memberActivityId, MemberType.SUPPORTERS);
		adminMemberService.deleteMemberIfNoActivity(memberId);
	}

	// 운영 서포터즈 구성원 일괄 삭제
	@Transactional
	@Audit(domain = ChangeHistoryDomain.MEMBER, action = ChangeActionType.DELETE)
	public int deleteMemberSupportersList(DeleteMembersRequest request) {
		DeleteMembersResult result = adminMemberActivityService.deleteMemberActivities(
			request.memberActivityIds(),
			MemberType.SUPPORTERS
		);
		adminMemberService.deleteMembersIfNoActivity(result.memberIds());
		return result.deletedCount();
	}
}
