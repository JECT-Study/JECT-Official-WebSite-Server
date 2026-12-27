package org.ject.support.admin.mail.service;

import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.ject.support.admin.mail.domain.MailScenario;
import org.ject.support.admin.mail.domain.MailScenarioRepository;
import org.ject.support.admin.mail.domain.ReservedMailVariable;
import org.ject.support.admin.mail.dto.DeleteMailScenariosRequest;
import org.ject.support.admin.mail.dto.MailScenarioRequest;
import org.ject.support.admin.mail.dto.MailScenarioResponse;
import org.ject.support.admin.mail.dto.MailScenarioVariableResponse;
import org.ject.support.admin.mail.dto.SearchMailScenarioRequest;
import org.ject.support.admin.mail.exception.MailErrorCode;
import org.ject.support.admin.mail.exception.MailException;
import org.ject.support.common.audit.Audit;
import org.ject.support.common.response.CursorPageResponse;
import org.ject.support.domain.changehistory.domain.ChangeActionType;
import org.ject.support.domain.changehistory.domain.ChangeHistoryDomain;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 메일 시나리오 조회/관리와 템플릿 검증을 담당하는 서비스입니다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MailScenarioService {

    private final MailScenarioRepository mailScenarioRepository;
    private final MailTemplateValidator mailTemplateValidator;

    // 활성 여부와 관계없이 메일 템플릿 상세 조회
    public MailScenarioResponse getScenario(Long scenarioId) {
        return MailScenarioResponse.from(findScenarioById(scenarioId));
    }

    // 메일 템플릿과 필터에 맞는 전체 개수를 커서 기반으로 조회
    public CursorPageResponse<MailScenarioResponse> searchScenarios(SearchMailScenarioRequest request) {
        int size = request.getSizeOrDefault();
        List<MailScenario> scenarios = mailScenarioRepository.findScenarios(request, size + 1);
        boolean hasNext = scenarios.size() > size;
        List<MailScenario> pageContent = hasNext ? scenarios.subList(0, size) : scenarios;
        Long nextCursor = hasNext ? pageContent.get(pageContent.size() - 1).getId() : null;
        List<MailScenarioResponse> content = pageContent.stream()
                .map(MailScenarioResponse::from)
                .toList();
        long totalCount = mailScenarioRepository.countScenarios(request);
        return CursorPageResponse.of(content, size, hasNext, nextCursor, totalCount);
    }

    public MailScenarioVariableResponse getScenarioVariables(Long scenarioId) {
        MailScenario scenario = findScenarioById(scenarioId);

        List<String> personalVariables = Stream.of(ReservedMailVariable.values())
                .map(Enum::name)
                .toList();

        return new MailScenarioVariableResponse(
                scenario.getId(),
                scenario.getName(),
                personalVariables
        );
    }

    @Transactional
    @Audit(domain = ChangeHistoryDomain.MAIL_TEMPLATE, action = ChangeActionType.CREATE)
    public MailScenarioResponse createScenario(MailScenarioRequest request) {
        validateTemplates(request.subjectTemplate(), request.bodyTemplate());

        MailScenario scenario = MailScenario.builder()
                .name(request.name())
                .category(request.category())
                .type(request.type())
                .subjectTemplate(request.subjectTemplate())
                .bodyTemplate(request.bodyTemplate())
                .active(request.active())
                .build();

        return MailScenarioResponse.from(mailScenarioRepository.save(scenario));
    }

    @Transactional
    @Audit(domain = ChangeHistoryDomain.MAIL_TEMPLATE, action = ChangeActionType.UPDATE)
    public MailScenarioResponse updateScenario(Long scenarioId, MailScenarioRequest request) {
        MailScenario scenario = findScenarioById(scenarioId);

        validateTemplates(request.subjectTemplate(), request.bodyTemplate());

        scenario.update(
                request.name(),
                request.category(),
                request.type(),
                request.subjectTemplate(),
                request.bodyTemplate(),
                request.active()
        );

        return MailScenarioResponse.from(scenario);
    }

    @Transactional
    @Audit(domain = ChangeHistoryDomain.MAIL_TEMPLATE, action = ChangeActionType.DELETE)
    public void deleteScenario(Long scenarioId) {
        MailScenario scenario = findScenarioById(scenarioId);
        mailScenarioRepository.delete(scenario);
    }

    // 존재하는 메일 템플릿 일괄 삭제 및 삭제 개수 반환
    @Transactional
    @Audit(domain = ChangeHistoryDomain.MAIL_TEMPLATE, action = ChangeActionType.DELETE)
    public int deleteScenarios(DeleteMailScenariosRequest request) {
        List<Long> scenarioIds = request.scenarioIds();
        if (scenarioIds.stream().distinct().count() != scenarioIds.size()) {
            throw new MailException(MailErrorCode.DUPLICATE_SCENARIO_ID);
        }
        List<MailScenario> scenarios = mailScenarioRepository.findAllById(scenarioIds);
        mailScenarioRepository.deleteAll(scenarios);
        return scenarios.size();
    }

    private MailScenario findScenarioById(Long scenarioId) {
        return mailScenarioRepository.findById(scenarioId)
                .orElseThrow(() -> new MailException(MailErrorCode.SCENARIO_NOT_FOUND));
    }

    private void validateTemplates(String subjectTemplate, String bodyTemplate) {
        // 1. 제목/본문 템플릿의 기본 문법을 검증합니다.
        mailTemplateValidator.validateSyntax(subjectTemplate);
        mailTemplateValidator.validateSyntax(bodyTemplate);

        // 2. 허용된 변수만 사용했는지 검증합니다.
        mailTemplateValidator.validateAllowedPlaceholders(subjectTemplate);
        mailTemplateValidator.validateAllowedPlaceholders(bodyTemplate);
    }
}
