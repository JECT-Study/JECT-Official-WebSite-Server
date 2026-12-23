package org.ject.support.admin.mail.service;

import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.ject.support.admin.mail.domain.ReservedMailVariable;
import org.ject.support.admin.mail.exception.MailErrorCode;
import org.ject.support.admin.mail.exception.MailException;
import org.ject.support.domain.applicant.entity.Applicant;
import org.ject.support.domain.apply.domain.Apply;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MailTemplateRenderService {

    private final MailTemplateEngine mailTemplateEngine;
    private final MailTemplateValidator mailTemplateValidator;

    public void validate(String subjectTemplate, String bodyTemplate) {
        mailTemplateValidator.validateSyntax(subjectTemplate);
        mailTemplateValidator.validateSyntax(bodyTemplate);
        if (subjectTemplate.isBlank() || subjectTemplate.length() < 2 || subjectTemplate.length() > 40) {
            throw new MailException(MailErrorCode.INVALID_SUBJECT);
        }
        mailTemplateValidator.validateAllowedPlaceholders(subjectTemplate);
        mailTemplateValidator.validateAllowedPlaceholders(bodyTemplate);
    }

    public RenderedMail render(Apply apply,
                               String subjectTemplate,
                               String bodyTemplate) {
        Map<String, Object> variables = buildVariables(apply);
        String subject = render(subjectTemplate, variables, apply.getId()).trim();
        String body = render(bodyTemplate, variables, apply.getId());
        return new RenderedMail(subject, body);
    }

    // 지원자 이름과 지원한 공고 제목을 시스템 변수로 매핑
    private Map<String, Object> buildVariables(Apply apply) {
        Map<String, Object> variables = new HashMap<>();

        Applicant applicant = apply.getApplicant();
        addVariable(variables, ReservedMailVariable.name.name(), applicant.getName());
        addVariable(variables, ReservedMailVariable.recruitment_name.name(), apply.getRecruit().getTitle());
        return variables;
    }

    private void addVariable(Map<String, Object> variables, String key, String value) {
        if (value != null) {
            variables.put(key, value);
        }
    }

    private String render(String template, Map<String, Object> variables, Long applyId) {
        String rendered = mailTemplateEngine.render(template, variables);
        mailTemplateValidator.validateResolvedTemplate(rendered, applyId);
        return rendered;
    }

    public record RenderedMail(String subject, String body) {
    }
}
