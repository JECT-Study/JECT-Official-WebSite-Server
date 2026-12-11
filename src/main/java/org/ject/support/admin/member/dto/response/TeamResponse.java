package org.ject.support.admin.member.dto.response;

import org.ject.support.domain.member.entity.Team;

import io.swagger.v3.oas.annotations.media.Schema;

public record TeamResponse(
	@Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
	Long teamId,
	@Schema(nullable = false, requiredMode = Schema.RequiredMode.REQUIRED)
	String teamName
) {
	public static TeamResponse from(Team team) {
		return new TeamResponse(team.getId(), team.getName());
	}
}
