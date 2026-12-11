package org.ject.support.admin.member.service;

import java.util.List;

import org.ject.support.admin.member.dto.response.TeamResponse;
import org.ject.support.domain.member.repository.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AdminMemberTeamService {

	private final TeamRepository teamRepository;

	// 기수에 속한 팀 목록을 ID 순서로 조회
	@Transactional(readOnly = true)
	public List<TeamResponse> getTeams(Long semesterId) {
		return teamRepository.findAllBySemesterIdOrderByIdAsc(semesterId).stream()
			.map(TeamResponse::from)
			.toList();
	}

	// 기수에 속한 팀 ID 목록 조회
	public List<Long> getTeamIdsBySemesterId(Long semesterId) {
		return teamRepository.findIdsBySemesterId(semesterId);
	}
}
