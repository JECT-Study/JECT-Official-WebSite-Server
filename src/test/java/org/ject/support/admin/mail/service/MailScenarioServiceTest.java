package org.ject.support.admin.mail.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import java.util.Optional;
import org.ject.support.admin.mail.domain.MailScenario;
import org.ject.support.admin.mail.domain.MailScenarioCategory;
import org.ject.support.admin.mail.domain.MailScenarioRepository;
import org.ject.support.admin.mail.domain.MailScenarioType;
import org.ject.support.admin.mail.dto.MailScenarioRequest;
import org.ject.support.admin.mail.dto.MailScenarioResponse;
import org.ject.support.admin.mail.dto.MailScenarioVariableResponse;
import org.ject.support.admin.mail.exception.MailErrorCode;
import org.ject.support.admin.mail.exception.MailException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MailScenarioServiceTest {

    @InjectMocks
    private MailScenarioService mailScenarioService;

    @Mock
    private MailScenarioRepository mailScenarioRepository;

    @Spy
    private MailTemplateValidator mailTemplateValidator = new MailTemplateValidator();

    // ── getScenarioVariables ──────────────────────────────

    @Test
    @DisplayName("시나리오에서 사용할 시스템 변수 목록을 반환한다")
    void getScenarioVariables() {
        Long scenarioId = 1L;
        MailScenario scenario = MailScenario.builder()
                .name("불합격 통지")
                .category(MailScenarioCategory.CLUB_MEMBER)
                .type(MailScenarioType.REJECT)
                .scenarioCode("MEMBER_REJECT")
                .subjectTemplate("subject")
                .bodyTemplate("body")
                .active(true)
                .build();

        given(mailScenarioRepository.findById(scenarioId)).willReturn(Optional.of(scenario));

        MailScenarioVariableResponse response = mailScenarioService.getScenarioVariables(scenarioId);

        assertThat(response.personalVariables()).containsExactly("name", "semester", "waitlistNumber");
    }

    // ── createScenario ────────────────────────────────────

    @Test
    @DisplayName("시나리오를 정상적으로 생성한다")
    void createScenario() {
        MailScenarioRequest request = new MailScenarioRequest(
                "테스트 시나리오",
                MailScenarioCategory.MAKERS,
                MailScenarioType.FIRST_PASS,
                "TEST_CODE",
                "제목",
                "본문",
                true);

        given(mailScenarioRepository.existsByScenarioCode(anyString())).willReturn(false);
        given(mailScenarioRepository.save(any())).willAnswer(invocation -> invocation.getArgument(0));

        MailScenarioResponse response = mailScenarioService.createScenario(request);

        assertThat(response.scenarioCode()).isEqualTo("TEST_CODE");
    }

    @Test
    void 사용자_변수가_포함된_템플릿은_등록할_수_없다() {
        // given
        MailScenarioRequest request = new MailScenarioRequest(
                "안내", MailScenarioCategory.GENERAL, MailScenarioType.ETC,
                "CUSTOM_VARIABLE", "안내 제목", "안내 링크: ${link}", true);

        // when & then
        assertThatThrownBy(() -> mailScenarioService.createScenario(request))
                .isInstanceOf(MailException.class)
                .hasMessageContaining("link")
                .extracting("errorCode")
                .isEqualTo(MailErrorCode.UNSUPPORTED_TEMPLATE_VARIABLE);
    }

    // ── updateScenario ────────────────────────────────────

    @Test
    @DisplayName("시나리오의 이름과 제목 및 본문을 수정한다")
    void 시나리오의_이름과_제목_및_본문을_수정한다() {
        Long scenarioId = 1L;
        MailScenario existing = MailScenario.builder()
                .name("기존")
                .category(MailScenarioCategory.GENERAL)
                .type(MailScenarioType.ETC)
                .scenarioCode("CODE")
                .subjectTemplate("기존 제목")
                .bodyTemplate("본문")
                .build();

        MailScenarioRequest request = new MailScenarioRequest(
                "수정",
                MailScenarioCategory.GENERAL,
                MailScenarioType.ETC,
                "CODE",
                "안녕", 
                "본문",
                true);

        given(mailScenarioRepository.findById(scenarioId)).willReturn(Optional.of(existing));
        given(mailScenarioRepository.existsByScenarioCodeAndIdNot(anyString(), any())).willReturn(false);

        MailScenarioResponse response = mailScenarioService.updateScenario(scenarioId, request);

        assertThat(response.name()).isEqualTo("수정");
        assertThat(response.subjectTemplate()).isEqualTo("안녕");
        assertThat(response.bodyTemplate()).isEqualTo("본문");
    }

    @Test
    @DisplayName("사용자 변수가 포함된 템플릿으로 수정할 수 없다")
    void 사용자_변수가_포함된_템플릿으로_수정할_수_없다() {
        Long scenarioId = 1L;
        MailScenario existing = MailScenario.builder()
                .name("기존")
                .category(MailScenarioCategory.GENERAL)
                .type(MailScenarioType.ETC)
                .scenarioCode("CODE")
                .subjectTemplate("기존 제목")
                .bodyTemplate("기존 본문")
                .build();

        MailScenarioRequest request = new MailScenarioRequest(
                "수정",
                MailScenarioCategory.GENERAL,
                MailScenarioType.ETC,
                "CODE",
                "안녕 ${OLD_VAR}", 
                "본문",
                true);

        given(mailScenarioRepository.findById(scenarioId)).willReturn(Optional.of(existing));

        assertThatThrownBy(() -> mailScenarioService.updateScenario(scenarioId, request))
                .isInstanceOf(MailException.class)
                .hasMessageContaining("OLD_VAR")
                .extracting("errorCode")
                .isEqualTo(MailErrorCode.UNSUPPORTED_TEMPLATE_VARIABLE);
    }

    // ── deleteScenario ────────────────────────────────────

    @Test
    @DisplayName("시나리오를 정상적으로 삭제한다")
    void deleteScenario() {
        Long scenarioId = 1L;
        MailScenario existing = MailScenario.builder().build();
        given(mailScenarioRepository.findById(scenarioId)).willReturn(Optional.of(existing));

        mailScenarioService.deleteScenario(scenarioId);

        then(mailScenarioRepository).should().delete(existing);
    }

}
