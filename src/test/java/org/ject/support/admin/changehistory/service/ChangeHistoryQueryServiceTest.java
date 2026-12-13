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
import org.ject.support.common.data.PageResponse;
import org.ject.support.domain.applicant.entity.Applicant;
import org.ject.support.domain.applicant.repository.ApplicantRepository;
import org.ject.support.domain.changehistory.domain.ChangeActionType;
import org.ject.support.domain.changehistory.domain.ChangeHistory;
import org.ject.support.domain.changehistory.domain.ChangeHistoryDomain;
import org.ject.support.domain.changehistory.repository.ChangeHistoryRepository;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

class ChangeHistoryQueryServiceTest extends UnitTestSupport {

    @InjectMocks
    private ChangeHistoryQueryService changeHistoryQueryService;

    @Mock
    private ChangeHistoryRepository changeHistoryRepository;

    @Mock
    private ApplicantRepository applicantRepository;

    private static final ChangeHistorySearchCondition CONDITION =
        new ChangeHistorySearchCondition(ChangeHistoryDomain.MEMBER, "563");
    private static final Pageable PAGEABLE = PageRequest.of(0, 20);

    @Test
    void 변경이력_목록을_조회하고_USER_작업자의_현재_이메일을_해석한다() {
        // given
        ChangeHistory first = createHistory(2L, ChangeActionType.UPDATE, AuditActorType.USER, 1L, null);
        ChangeHistory second = createHistory(1L, ChangeActionType.CREATE, AuditActorType.USER, 2L, null);
        Page<ChangeHistory> page = PageResponse.from(List.of(first, second), PAGEABLE, 2);
        given(changeHistoryRepository.findHistories(CONDITION, PAGEABLE)).willReturn(page);

        Applicant actor1 = mockApplicant(1L, "admin@ject.kr");
        Applicant actor2 = mockApplicant(2L, "supporter@ject.kr");
        given(applicantRepository.findAllById(Set.of(1L, 2L))).willReturn(List.of(actor1, actor2));

        // when
        var result = changeHistoryQueryService.searchChangeHistories(CONDITION, PAGEABLE);

        // then
        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getContent().get(0).id()).isEqualTo(2L);
        assertThat(result.getContent().get(0).domain()).isEqualTo("MEMBER");
        assertThat(result.getContent().get(0).targetId()).isEqualTo("563");
        assertThat(result.getContent().get(0).actionType()).isEqualTo("수정");
        assertThat(result.getContent().get(0).changedAt()).isEqualTo("2026. 12. 07 14:00:00");
        assertThat(result.getContent().get(0).actorType()).isEqualTo(AuditActorType.USER);
        assertThat(result.getContent().get(0).actorId()).isEqualTo(1L);
        assertThat(result.getContent().get(0).actorName()).isEqualTo("admin@ject.kr");
        assertThat(result.getContent().get(1).actorName()).isEqualTo("supporter@ject.kr");
        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getNumber()).isEqualTo(0);
        assertThat(result.getSize()).isEqualTo(20);
    }

    @Test
    void 두_번째_페이지를_조회한다() {
        // given
        Pageable pageable = PageRequest.of(1, 2);
        ChangeHistory history = createHistory(1L, ChangeActionType.UPDATE, AuditActorType.USER, 1L, null);
        Page<ChangeHistory> page = PageResponse.from(List.of(history), pageable, 5);
        given(changeHistoryRepository.findHistories(CONDITION, pageable)).willReturn(page);
        Applicant actor = mockApplicant(1L, "admin@ject.kr");
        given(applicantRepository.findAllById(any())).willReturn(List.of(actor));

        // when
        var result = changeHistoryQueryService.searchChangeHistories(CONDITION, pageable);

        // then
        assertThat(result.getContent()).extracting(ChangeHistoryResponse::id).containsExactly(1L);
        assertThat(result.getTotalElements()).isEqualTo(5);
        assertThat(result.getNumber()).isEqualTo(1);
        assertThat(result.getSize()).isEqualTo(2);
        assertThat(result.getTotalPages()).isEqualTo(3);
    }

    @Test
    void SYSTEM_작업자는_actorKey로_표시하고_이메일을_조회하지_않는다() {
        // given
        ChangeHistory history = createHistory(1L, ChangeActionType.CREATE, AuditActorType.SYSTEM, null, "RECRUIT_SCHEDULER");
        Page<ChangeHistory> page = PageResponse.from(List.of(history), PAGEABLE, 1);
        given(changeHistoryRepository.findHistories(CONDITION, PAGEABLE)).willReturn(page);

        // when
        var result = changeHistoryQueryService.searchChangeHistories(CONDITION, PAGEABLE);

        // then
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).actorType()).isEqualTo(AuditActorType.SYSTEM);
        assertThat(result.getContent().get(0).actorId()).isNull();
        assertThat(result.getContent().get(0).actorName()).isEqualTo("RECRUIT_SCHEDULER");
        verify(applicantRepository, never()).findAllById(any());
    }

    @Test
    void 대상_ID_없이_도메인_전체_이력을_조회한다() {
        // given
        var condition = new ChangeHistorySearchCondition(ChangeHistoryDomain.MEMBER, null);
        ChangeHistory history = createHistory(1L, ChangeActionType.CREATE, AuditActorType.SYSTEM, null, "RECRUIT_SCHEDULER");
        Page<ChangeHistory> page = PageResponse.from(List.of(history), PAGEABLE, 1);
        given(changeHistoryRepository.findHistories(condition, PAGEABLE)).willReturn(page);

        // when
        var result = changeHistoryQueryService.searchChangeHistories(condition, PAGEABLE);

        // then
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).targetId()).isEqualTo("563");
        assertThat(result.getTotalElements()).isEqualTo(1);
    }

    @Test
    void 결과가_없으면_빈_페이지를_반환한다() {
        // given
        Page<ChangeHistory> page = PageResponse.from(List.of(), PAGEABLE, 0);
        given(changeHistoryRepository.findHistories(CONDITION, PAGEABLE)).willReturn(page);

        // when
        var result = changeHistoryQueryService.searchChangeHistories(CONDITION, PAGEABLE);

        // then
        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getNumber()).isEqualTo(0);
        verify(applicantRepository, never()).findAllById(any());
    }

    private ChangeHistory createHistory(Long id, ChangeActionType actionType, AuditActorType actorType,
        Long actorId, String actorKey) {
        AuditActor actor = actorType == AuditActorType.USER
            ? AuditActor.user(actorId)
            : AuditActor.system(actorKey);
        ChangeHistory history = ChangeHistory.create(ChangeHistoryDomain.MEMBER, actionType, "563", actor, List.of());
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
