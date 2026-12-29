package org.ject.support.admin.mail.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.ject.support.admin.mail.dto.DeleteMailScenariosRequest;
import org.ject.support.admin.mail.dto.MailScenarioRequest;
import org.ject.support.admin.mail.dto.MailScenarioResponse;
import org.ject.support.admin.mail.dto.MailScenarioVariableResponse;
import org.ject.support.admin.mail.dto.MailPreviewResponse;
import org.ject.support.admin.mail.dto.PreviewMailRequest;
import org.ject.support.admin.mail.dto.SearchMailScenarioRequest;
import org.ject.support.admin.mail.service.MailPreviewService;
import org.ject.support.admin.mail.service.MailScenarioService;
import org.ject.support.common.response.CursorPageResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/mails/scenarios")
public class AdminMailScenarioController implements AdminMailScenarioApiSpec {

    private final MailScenarioService mailScenarioService;
    private final MailPreviewService mailPreviewService;

    @Override
    @GetMapping("/{scenarioId}")
    public MailScenarioResponse getScenario(@PathVariable Long scenarioId) {
        return mailScenarioService.getScenario(scenarioId);
    }

    @Override
    @GetMapping
    public CursorPageResponse<MailScenarioResponse> searchScenarios(
            @ModelAttribute @Valid SearchMailScenarioRequest request) {
        return mailScenarioService.searchScenarios(request);
    }

    @Override
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MailScenarioResponse createScenario(@RequestBody @Valid MailScenarioRequest request) {
        return mailScenarioService.createScenario(request);
    }

    @Override
    @PutMapping("/{scenarioId}")
    public MailScenarioResponse updateScenario(@PathVariable Long scenarioId,
                                               @RequestBody @Valid MailScenarioRequest request) {
        return mailScenarioService.updateScenario(scenarioId, request);
    }

    @Override
    @DeleteMapping("/{scenarioId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteScenario(@PathVariable Long scenarioId) {
        mailScenarioService.deleteScenario(scenarioId);
    }

    // 선택한 메일 템플릿 일괄 삭제
    @Override
    @DeleteMapping
    public int deleteScenarios(@RequestBody @Valid DeleteMailScenariosRequest request) {
        return mailScenarioService.deleteScenarios(request);
    }

    @Override
    @GetMapping("/{scenarioId}/variables")
    public MailScenarioVariableResponse getVariablesByScenario(@PathVariable Long scenarioId) {
        return mailScenarioService.getScenarioVariables(scenarioId);
    }

    @Override
    @PostMapping("/preview")
    public MailPreviewResponse preview(@RequestBody @Valid PreviewMailRequest request) {
        return mailPreviewService.preview(request);
    }
}
