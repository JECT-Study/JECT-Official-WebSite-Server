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

@Import({QueryDslTestConfig.class, ChangeHistoryQueryRepositoryImpl.class})
@DataJpaTest
class ChangeHistoryQueryRepositoryTest {

    @Autowired
    ChangeHistoryRepository changeHistoryRepository;

    @Test
    @DisplayName("도메인과 대상 ID로 변경이력을 최신순으로 조회한다")
    void 도메인과_대상_ID로_변경이력을_최신순으로_조회한다() {
        // given
        saveHistory("MEMBER", "563", ChangeActionType.CREATE);
        saveHistory("MEMBER", "563", ChangeActionType.UPDATE);
        saveHistory("MEMBER", "563", ChangeActionType.UPDATE);
        saveHistory("MEMBER", "564", ChangeActionType.UPDATE);
        saveHistory("APPLY", "563", ChangeActionType.UPDATE);
        var condition = new ChangeHistorySearchCondition(ChangeHistoryDomain.MEMBER, "563", null, 30);

        // when
        List<ChangeHistory> result = changeHistoryRepository.findHistories(condition, 31);

        // then
        assertThat(result).hasSize(3);
        assertThat(result.get(0).getId()).isGreaterThan(result.get(1).getId());
        assertThat(result.get(1).getId()).isGreaterThan(result.get(2).getId());
        assertThat(result).extracting(ChangeHistory::getDomain).containsOnly("MEMBER");
        assertThat(result).extracting(ChangeHistory::getTargetId).containsOnly("563");
    }

    @Test
    @DisplayName("커서 이후의 변경이력만 조회한다")
    void 커서_이후의_변경이력만_조회한다() {
        // given
        ChangeHistory oldest = saveHistory("MEMBER", "563", ChangeActionType.CREATE);
        ChangeHistory middle = saveHistory("MEMBER", "563", ChangeActionType.UPDATE);
        ChangeHistory newest = saveHistory("MEMBER", "563", ChangeActionType.UPDATE);
        var condition = new ChangeHistorySearchCondition(ChangeHistoryDomain.MEMBER, "563", middle.getId(), 30);

        // when
        List<ChangeHistory> result = changeHistoryRepository.findHistories(condition, 31);

        // then
        assertThat(result).extracting(ChangeHistory::getId)
            .containsExactly(oldest.getId());
        assertThat(result).doesNotContain(newest);
    }

    @Test
    @DisplayName("커서와 관계없이 필터에 맞는 전체 개수를 조회한다")
    void 커서와_관계없이_필터에_맞는_전체_개수를_조회한다() {
        // given
        saveHistory("MEMBER", "563", ChangeActionType.CREATE);
        saveHistory("MEMBER", "563", ChangeActionType.UPDATE);
        saveHistory("MEMBER", "563", ChangeActionType.UPDATE);
        saveHistory("MEMBER", "564", ChangeActionType.UPDATE);
        var condition = new ChangeHistorySearchCondition(ChangeHistoryDomain.MEMBER, "563", 1L, 30);

        // when
        long total = changeHistoryRepository.countHistories(condition);

        // then
        assertThat(total).isEqualTo(3);
    }

    @Test
    @DisplayName("대상 ID 없이 도메인 전체 변경이력을 조회한다")
    void 대상_ID_없이_도메인_전체_변경이력을_조회한다() {
        // given
        saveHistory("MEMBER", "563", ChangeActionType.CREATE);
        saveHistory("MEMBER", "564", ChangeActionType.UPDATE);
        saveHistory("APPLY", "563", ChangeActionType.UPDATE);
        var condition = new ChangeHistorySearchCondition(ChangeHistoryDomain.MEMBER, null, null, 30);

        // when
        List<ChangeHistory> result = changeHistoryRepository.findHistories(condition, 31);
        long total = changeHistoryRepository.countHistories(condition);

        // then
        assertThat(result).hasSize(2);
        assertThat(result).extracting(ChangeHistory::getTargetId).containsExactlyInAnyOrder("563", "564");
        assertThat(total).isEqualTo(2);
    }

    @Test
    @DisplayName("결과가 없으면 빈 목록과 0을 반환한다")
    void 결과가_없으면_빈_목록과_0을_반환한다() {
        // given
        saveHistory("MEMBER", "563", ChangeActionType.CREATE);
        var condition = new ChangeHistorySearchCondition(ChangeHistoryDomain.MEMBER, "999", null, 30);

        // when
        List<ChangeHistory> result = changeHistoryRepository.findHistories(condition, 31);
        long total = changeHistoryRepository.countHistories(condition);

        // then
        assertThat(result).isEmpty();
        assertThat(total).isZero();
    }

    private ChangeHistory saveHistory(String domain, String targetId, ChangeActionType actionType) {
        ChangeHistory history = ChangeHistory.create(
            domain, actionType, targetId, AuditActor.user(1L), List.of());
        return changeHistoryRepository.save(history);
    }
}
