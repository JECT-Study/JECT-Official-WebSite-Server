package org.ject.support.admin.mail.service;

import java.util.HashSet;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.ject.support.admin.mail.domain.MailScenario;
import org.ject.support.admin.mail.domain.MailScenarioRepository;
import org.ject.support.admin.mail.dto.SendMailDispatchRequest;
import org.ject.support.admin.mail.exception.MailErrorCode;
import org.ject.support.admin.mail.exception.MailException;
import org.ject.support.domain.apply.domain.Apply;
import org.ject.support.domain.apply.domain.ApplyStatus;
import org.ject.support.domain.apply.exception.ApplyErrorCode;
import org.ject.support.domain.apply.exception.ApplyException;
import org.ject.support.domain.apply.repository.ApplyRepository;
import org.ject.support.domain.recruit.exception.RecruitErrorCode;
import org.ject.support.domain.recruit.exception.RecruitException;
import org.ject.support.domain.recruit.repository.RecruitRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MailDispatchPreparationService {

    private static final int MAX_TARGET_COUNT = 500;

    private final MailScenarioRepository mailScenarioRepository;
    private final RecruitRepository recruitRepository;
    private final ApplyRepository applyRepository;
    private final MailTemplateRenderService mailTemplateRenderService;

    // 수정한 제목과 본문을 우선 적용해 수신자별 발송 내용 준비
    public MailDispatchPlan prepare(SendMailDispatchRequest request,
                                    Long requestedByAdminId,
                                    String idempotencyKey) {
        validateApplyIds(request.applyIds());
        validateRecruit(request.recruitId());
        MailScenario scenario = findActiveScenario(request.scenarioId());

        String subjectTemplate = request.subjectOverride() == null
                ? scenario.getSubjectTemplate()
                : request.subjectOverride();
        String bodyTemplate = request.bodyOverride() == null
                ? scenario.getBodyTemplate()
                : request.bodyOverride();
        mailTemplateRenderService.validate(subjectTemplate, bodyTemplate);

        List<Apply> applies = applyRepository.findAllByIdAndStatusWithApplicantRecruitAndForm(
                request.applyIds(), ApplyStatus.SUBMITTED);
        // 같은 공고의 동일한 선정 결과인지 검증
        validateTargets(request.recruitId(), request.applyIds(), applies);

        // 지원자별 변수를 치환한 결과를 발송 대상에 저장합니다.
        List<MailDispatchPlan.Target> targets = applies.stream()
                .map(apply -> prepareTarget(apply, subjectTemplate, bodyTemplate))
                .toList();

        return new MailDispatchPlan(
                request.scenarioId(),
                request.recruitId(),
                requestedByAdminId,
                idempotencyKey,
                subjectTemplate,
                bodyTemplate,
                targets,
                scenario.getType()
        );
    }

    private MailDispatchPlan.Target prepareTarget(Apply apply,
                                                  String subjectTemplate,
                                                  String bodyTemplate) {
        MailTemplateRenderService.RenderedMail rendered = mailTemplateRenderService.render(
                apply, subjectTemplate, bodyTemplate);
        return new MailDispatchPlan.Target(
                apply.getId(), apply.getApplicant().getEmail(), rendered.subject(), rendered.body(),
                apply.getSelectionResult().name());
    }

    private void validateApplyIds(List<Long> applyIds) {
        if (applyIds == null || applyIds.isEmpty() || applyIds.size() > MAX_TARGET_COUNT) {
            throw new MailException(MailErrorCode.INVALID_DISPATCH_TARGET_COUNT);
        }
        if (new HashSet<>(applyIds).size() != applyIds.size()) {
            throw new ApplyException(ApplyErrorCode.DUPLICATE_APPLY_ID);
        }
    }

    private void validateRecruit(Long recruitId) {
        if (!recruitRepository.existsById(recruitId)) {
            throw new RecruitException(RecruitErrorCode.NOT_FOUND_RECRUIT);
        }
    }

    private MailScenario findActiveScenario(Long scenarioId) {
        MailScenario scenario = mailScenarioRepository.findById(scenarioId)
                .orElseThrow(() -> new MailException(MailErrorCode.SCENARIO_NOT_FOUND));
        if (!scenario.isActive()) {
            throw new MailException(MailErrorCode.INACTIVE_SCENARIO);
        }
        return scenario;
    }

    private void validateTargets(Long recruitId, List<Long> applyIds, List<Apply> applies) {
        if (applies.size() != applyIds.size()
                || applies.stream().anyMatch(apply -> !recruitId.equals(apply.getRecruit().getId()))) {
            throw new MailException(MailErrorCode.INVALID_DISPATCH_TARGETS);
        }
        if (applies.stream().map(Apply::getSelectionResult).distinct().count() > 1) {
            throw new MailException(MailErrorCode.INVALID_DISPATCH_SELECTION_RESULTS);
        }
    }
}
