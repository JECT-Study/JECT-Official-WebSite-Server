package org.ject.support.admin.changehistory.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.ject.support.admin.changehistory.dto.ChangeHistoryResponse;
import org.ject.support.admin.changehistory.dto.ChangeHistorySearchCondition;
import org.ject.support.common.audit.actor.AuditActorType;
import org.ject.support.common.response.CursorPageResponse;
import org.ject.support.domain.applicant.entity.Applicant;
import org.ject.support.domain.applicant.repository.ApplicantRepository;
import org.ject.support.domain.changehistory.domain.ChangeHistory;
import org.ject.support.domain.changehistory.repository.ChangeHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChangeHistoryQueryService {

    private final ChangeHistoryRepository changeHistoryRepository;
    private final ApplicantRepository applicantRepository;

    // 도메인과 대상 ID에 맞는 변경이력과 필터에 맞는 전체 개수를 커서 기반으로 조회
    public CursorPageResponse<ChangeHistoryResponse> searchChangeHistories(ChangeHistorySearchCondition condition) {
        int size = condition.getSizeOrDefault();
        List<ChangeHistory> histories = changeHistoryRepository.findHistories(condition, size + 1);

        boolean hasNext = histories.size() > size;
        List<ChangeHistory> pageContent = hasNext ? histories.subList(0, size) : histories;
        Long nextCursor = hasNext ? pageContent.get(pageContent.size() - 1).getId() : null;

        Map<Long, String> actorEmails = findActorEmails(pageContent);
        List<ChangeHistoryResponse> content = pageContent.stream()
            .map(history -> ChangeHistoryResponse.from(history, actorEmails))
            .toList();

        long totalCount = changeHistoryRepository.countHistories(condition);

        return CursorPageResponse.of(content, size, hasNext, nextCursor, totalCount);
    }

    // USER 작업자의 현재 이메일을 한 번의 조회로 해석
    private Map<Long, String> findActorEmails(List<ChangeHistory> histories) {
        Set<Long> actorIds = histories.stream()
            .filter(history -> history.getActorType() == AuditActorType.USER)
            .map(ChangeHistory::getActorId)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());

        if (actorIds.isEmpty()) {
            return Map.of();
        }

        return applicantRepository.findAllById(actorIds).stream()
            .collect(Collectors.toMap(Applicant::getId, Applicant::getEmail));
    }
}
