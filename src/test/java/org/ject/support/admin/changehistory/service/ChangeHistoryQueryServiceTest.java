package org.ject.support.admin.changehistory.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.ject.support.admin.changehistory.dto.ChangeHistoryResponse;
import org.ject.support.admin.changehistory.dto.ChangeHistorySearchCondition;
import org.ject.support.base.UnitTestSupport;
import org.ject.support.common.audit.actor.AuditActor;
import org.ject.support.common.audit.actor.AuditActorType;
import org.ject.support.domain.applicant.entity.Applicant;
import org.ject.support.domain.applicant.repository.ApplicantRepository;
import org.ject.support.domain.changehistory.domain.ChangeActionType;
import org.ject.support.domain.changehistory.domain.ChangeHistory;
import org.ject.support.domain.changehistory.domain.ChangeHistoryDomain;
import org.ject.support.domain.changehistory.repository.ChangeHistoryRepository;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.test.util.ReflectionTestUtils;

class ChangeHistoryQueryServiceTest extends UnitTestSupport {

    @InjectMocks
    private ChangeHistoryQueryService changeHistoryQueryService;

    @Mock
    private ChangeHistoryRepository changeHistoryRepository;

    @Mock
    private ApplicantRepository applicantRepository;

    private static final ChangeHistorySearchCondition CONDITION =
        new ChangeHistorySearchCondition(ChangeHistoryDomain.MEMBER, "563", null, 20);

    @Test
    void 변경이력_목록을_조회하고_USER_작업자의_현재_이메일을_해석한다() {
        // given
        ChangeHistory first = createHistory(2L, ChangeActionType.UPDATE, AuditActorType.USER, 1L, null);
        ChangeHistory second = createHistory(1L, ChangeActionType.CREATE, AuditActorType.USER, 2L, null);
        given(changeHistoryRepository.findHistories(CONDITION, 21)).willReturn(List.of(first, second));
        given(changeHistoryRepository.countHistories(CONDITION)).willReturn(2L);

        Applicant actor1 = mockApplicant(1L, "admin@ject.kr");
        Applicant actor2 = mockApplicant(2L, "supporter@ject.kr");
        given(applicantRepository.findAllById(Set.of(1L, 2L))).willReturn(List.of(actor1, actor2));

        // when
        var result = changeHistoryQueryService.searchChangeHistories(CONDITION);

        // then
        assertThat(result.content()).hasSize(2);
        assertThat(result.content().get(0).id()).isEqualTo(2L);
        assertThat(result.content().get(0).domain()).isEqualTo("MEMBER");
        assertThat(result.content().get(0).targetId()).isEqualTo("563");
        assertThat(result.content().get(0).actionType()).isEqualTo("수정");
        assertThat(result.content().get(0).changedAt()).isEqualTo("2026. 12. 07 14:00:00");
        assertThat(result.content().get(0).actorType()).isEqualTo(AuditActorType.USER);
        assertThat(result.content().get(0).actorId()).isEqualTo(1L);
        assertThat(result.content().get(0).actorName()).isEqualTo("admin@ject.kr");
        assertThat(result.content().get(1).actorName()).isEqualTo("supporter@ject.kr");
        assertThat(result.size()).isEqualTo(20);
        assertThat(result.hasNext()).isFalse();
        assertThat(result.nextCursor()).isNull();
        assertThat(result.totalCount()).isEqualTo(2);
    }

    @Test
    void 다음_페이지가_있으면_요청_개수만큼만_반환하고_다음_커서를_제공한다() {
        // given
        var condition = new ChangeHistorySearchCondition(ChangeHistoryDomain.MEMBER, "563", null, 1);
        ChangeHistory first = createHistory(3L, ChangeActionType.UPDATE, AuditActorType.USER, 1L, null);
        ChangeHistory second = createHistory(2L, ChangeActionType.UPDATE, AuditActorType.USER, 1L, null);
        given(changeHistoryRepository.findHistories(condition, 2)).willReturn(List.of(first, second));
        given(changeHistoryRepository.countHistories(condition)).willReturn(5L);
        Applicant actor = mockApplicant(1L, "admin@ject.kr");
        given(applicantRepository.findAllById(any())).willReturn(List.of(actor));

        // when
        var result = changeHistoryQueryService.searchChangeHistories(condition);

        // then
        assertThat(result.content()).extracting(ChangeHistoryResponse::id).containsExactly(3L);
        assertThat(result.hasNext()).isTrue();
        assertThat(result.nextCursor()).isEqualTo(3L);
        assertThat(result.totalCount()).isEqualTo(5);
    }

    @Test
    void SYSTEM_작업자는_actorKey로_표시하고_이메일을_조회하지_않는다() {
        // given
        ChangeHistory history = createHistory(1L, ChangeActionType.CREATE, AuditActorType.SYSTEM, null, "RECRUIT_SCHEDULER");
        given(changeHistoryRepository.findHistories(CONDITION, 21)).willReturn(List.of(history));
        given(changeHistoryRepository.countHistories(CONDITION)).willReturn(1L);

        // when
        var result = changeHistoryQueryService.searchChangeHistories(CONDITION);

        // then
        assertThat(result.content()).hasSize(1);
        assertThat(result.content().get(0).actorType()).isEqualTo(AuditActorType.SYSTEM);
        assertThat(result.content().get(0).actorId()).isNull();
        assertThat(result.content().get(0).actorName()).isEqualTo("RECRUIT_SCHEDULER");
        verify(applicantRepository, never()).findAllById(any());
    }

    @Test
    void 대상_ID_없이_도메인_전체_이력을_조회한다() {
        // given
        var condition = new ChangeHistorySearchCondition(ChangeHistoryDomain.MEMBER, null, null, 20);
        ChangeHistory history = createHistory(1L, ChangeActionType.CREATE, AuditActorType.SYSTEM, null, "RECRUIT_SCHEDULER");
        given(changeHistoryRepository.findHistories(condition, 21)).willReturn(List.of(history));
        given(changeHistoryRepository.countHistories(condition)).willReturn(1L);

        // when
        var result = changeHistoryQueryService.searchChangeHistories(condition);

        // then
        assertThat(result.content()).hasSize(1);
        assertThat(result.content().get(0).targetId()).isEqualTo("563");
        assertThat(result.totalCount()).isEqualTo(1);
    }

    @Test
    void 결과가_없으면_빈_페이지를_반환한다() {
        // given
        given(changeHistoryRepository.findHistories(CONDITION, 21)).willReturn(List.of());
        given(changeHistoryRepository.countHistories(CONDITION)).willReturn(0L);

        // when
        var result = changeHistoryQueryService.searchChangeHistories(CONDITION);

        // then
        assertThat(result.content()).isEmpty();
        assertThat(result.hasNext()).isFalse();
        assertThat(result.nextCursor()).isNull();
        assertThat(result.totalCount()).isZero();
        verify(applicantRepository, never()).findAllById(any());
    }

    private ChangeHistory createHistory(Long id, ChangeActionType actionType, AuditActorType actorType,
        Long actorId, String actorKey) {
        AuditActor actor = actorType == AuditActorType.USER
            ? AuditActor.user(actorId)
            : AuditActor.system(actorKey);
        ChangeHistory history = ChangeHistory.create("MEMBER", actionType, "563", actor, List.of());
        ReflectionTestUtils.setField(history, "id", id);
        ReflectionTestUtils.setField(history, "createdAt", LocalDateTime.of(2026, 12, 7, 14, 0));
        return history;
    }

    private Applicant mockApplicant(Long id, String email) {
        Applicant applicant = mock(Applicant.class);
        when(applicant.getId()).thenReturn(id);
        when(applicant.getEmail()).thenReturn(email);
        return applicant;
    }
}
