package org.ject.support.domain.changehistory.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.ject.support.admin.changehistory.dto.ChangeHistorySearchCondition;
import org.ject.support.common.audit.actor.AuditActor;
import org.ject.support.domain.changehistory.domain.ChangeActionType;
import org.ject.support.domain.changehistory.domain.ChangeHistory;
import org.ject.support.domain.changehistory.domain.ChangeHistoryDomain;
import org.ject.support.testconfig.QueryDslTestConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

@Import({QueryDslTestConfig.class, ChangeHistoryQueryRepositoryImpl.class})
@DataJpaTest
class ChangeHistoryQueryRepositoryTest {

    @Autowired
    ChangeHistoryRepository changeHistoryRepository;

    @Test
    @DisplayName("도메인과 대상 ID로 변경이력을 최신순으로 조회한다")
    void 도메인과_대상_ID로_변경이력을_최신순으로_조회한다() {
        // given
        saveHistory(ChangeHistoryDomain.MEMBER, "563", ChangeActionType.CREATE);
        saveHistory(ChangeHistoryDomain.MEMBER, "563", ChangeActionType.UPDATE);
        saveHistory(ChangeHistoryDomain.MEMBER, "563", ChangeActionType.UPDATE);
        saveHistory(ChangeHistoryDomain.MEMBER, "564", ChangeActionType.UPDATE);
        saveHistory(ChangeHistoryDomain.APPLY, "563", ChangeActionType.UPDATE);
        var condition = new ChangeHistorySearchCondition(ChangeHistoryDomain.MEMBER, "563");
        Pageable pageable = PageRequest.of(0, 30);

        // when
        Page<ChangeHistory> result = changeHistoryRepository.findHistories(condition, pageable);

        // then
        assertThat(result.getContent()).hasSize(3);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getContent().get(0).getId()).isGreaterThan(result.getContent().get(1).getId());
        assertThat(result.getContent().get(1).getId()).isGreaterThan(result.getContent().get(2).getId());
        assertThat(result.getContent()).extracting(ChangeHistory::getDomain).containsOnly(ChangeHistoryDomain.MEMBER);
        assertThat(result.getContent()).extracting(ChangeHistory::getTargetId).containsOnly("563");
    }

    @Test
    @DisplayName("페이지네이션으로 두 번째 페이지를 조회한다")
    void 페이지네이션으로_두_번째_페이지를_조회한다() {
        // given
        saveHistory(ChangeHistoryDomain.MEMBER, "563", ChangeActionType.CREATE);
        saveHistory(ChangeHistoryDomain.MEMBER, "563", ChangeActionType.UPDATE);
        saveHistory(ChangeHistoryDomain.MEMBER, "563", ChangeActionType.UPDATE);
        var condition = new ChangeHistorySearchCondition(ChangeHistoryDomain.MEMBER, "563");
        Pageable pageable = PageRequest.of(1, 2);

        // when
        Page<ChangeHistory> result = changeHistoryRepository.findHistories(condition, pageable);

        // then
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getTotalPages()).isEqualTo(2);
        assertThat(result.getNumber()).isEqualTo(1);
    }

    @Test
    @DisplayName("대상 ID 없이 도메인 전체 변경이력을 조회한다")
    void 대상_ID_없이_도메인_전체_변경이력을_조회한다() {
        // given
        saveHistory(ChangeHistoryDomain.MEMBER, "563", ChangeActionType.CREATE);
        saveHistory(ChangeHistoryDomain.MEMBER, "564", ChangeActionType.UPDATE);
        saveHistory(ChangeHistoryDomain.APPLY, "563", ChangeActionType.UPDATE);
        var condition = new ChangeHistorySearchCondition(ChangeHistoryDomain.MEMBER, null);
        Pageable pageable = PageRequest.of(0, 30);

        // when
        Page<ChangeHistory> result = changeHistoryRepository.findHistories(condition, pageable);

        // then
        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getContent()).extracting(ChangeHistory::getTargetId).containsExactlyInAnyOrder("563", "564");
    }

    @Test
    @DisplayName("결과가 없으면 빈 페이지를 반환한다")
    void 결과가_없으면_빈_페이지를_반환한다() {
        // given
        saveHistory(ChangeHistoryDomain.MEMBER, "563", ChangeActionType.CREATE);
        var condition = new ChangeHistorySearchCondition(ChangeHistoryDomain.MEMBER, "999");
        Pageable pageable = PageRequest.of(0, 30);

        // when
        Page<ChangeHistory> result = changeHistoryRepository.findHistories(condition, pageable);

        // then
        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
    }

    private ChangeHistory saveHistory(ChangeHistoryDomain domain, String targetId, ChangeActionType actionType) {
        ChangeHistory history = ChangeHistory.create(
            domain, actionType, targetId, AuditActor.user(1L), List.of());
        return changeHistoryRepository.save(history);
    }
}
