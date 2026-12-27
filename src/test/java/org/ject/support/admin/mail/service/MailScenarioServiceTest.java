package org.ject.support.admin.mail.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.util.ReflectionTestUtils.setField;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.ject.support.admin.mail.domain.MailScenario;
import org.ject.support.admin.mail.domain.MailScenarioCategory;
import org.ject.support.admin.mail.domain.MailScenarioRepository;
import org.ject.support.admin.mail.domain.MailScenarioType;
import org.ject.support.admin.mail.dto.DeleteMailScenariosRequest;
import org.ject.support.admin.mail.dto.MailScenarioRequest;
import org.ject.support.admin.mail.dto.SearchMailScenarioRequest;
import org.ject.support.admin.mail.dto.MailScenarioResponse;
import org.ject.support.admin.mail.dto.MailScenarioVariableResponse;
import org.ject.support.admin.mail.exception.MailErrorCode;
import org.ject.support.admin.mail.exception.MailException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("활성 여부와 관계없이 메일 템플릿 상세를 조회한다")
    void 활성_여부와_관계없이_메일_템플릿_상세를_조회한다(boolean active) {
        // given
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 27, 10, 0);
        MailScenario scenario = MailScenario.builder().name("결과 안내")
                .category(MailScenarioCategory.CLUB_MEMBER).type(MailScenarioType.FINAL_PASS)
                .subjectTemplate("{name}님 안내").bodyTemplate("<p>{recruitment_name} 안내</p>")
                .active(active).build();
        setField(scenario, "id", 1L);
        setField(scenario, "createdAt", createdAt);
        given(mailScenarioRepository.findById(1L)).willReturn(Optional.of(scenario));

        // when
        MailScenarioResponse response = mailScenarioService.getScenario(1L);

        // then
        assertThat(response).isEqualTo(new MailScenarioResponse(1L, "결과 안내", MailScenarioCategory.CLUB_MEMBER,
                MailScenarioType.FINAL_PASS, "{name}님 안내", "<p>{recruitment_name} 안내</p>", active, createdAt));
    }

    @Test
    @DisplayName("존재하지 않는 메일 템플릿은 상세를 조회할 수 없다")
    void 존재하지_않는_메일_템플릿은_상세를_조회할_수_없다() {
        // given
        given(mailScenarioRepository.findById(999L)).willReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> mailScenarioService.getScenario(999L))
                .isInstanceOf(MailException.class)
                .extracting("errorCode").isEqualTo(MailErrorCode.SCENARIO_NOT_FOUND);
    }

    @Test
    @DisplayName("요청 개수만큼 템플릿을 반환하고 다음 커서를 제공한다")
    void 요청_개수만큼_템플릿을_반환하고_다음_커서를_제공한다() {
        // given
        var request = new SearchMailScenarioRequest(null, null, null, 1);
        MailScenario first = MailScenario.builder().name("첫 번째")
                .category(MailScenarioCategory.CLUB_MEMBER).type(MailScenarioType.REJECT)
                .subjectTemplate("제목").bodyTemplate("본문").active(true).build();
        MailScenario second = MailScenario.builder().name("두 번째")
                .category(MailScenarioCategory.CLUB_MEMBER).type(MailScenarioType.REJECT)
                .subjectTemplate("제목").bodyTemplate("본문").active(true).build();
        setField(first, "id", 2L);
        setField(second, "id", 1L);
        given(mailScenarioRepository.findScenarios(request, 2)).willReturn(List.of(first, second));
        given(mailScenarioRepository.countScenarios(request)).willReturn(3L);

        // when
        var result = mailScenarioService.searchScenarios(request);

        // then
        assertThat(result.content()).extracting(MailScenarioResponse::id).containsExactly(2L);
        assertThat(result.hasNext()).isTrue();
        assertThat(result.nextCursor()).isEqualTo(2L);
        assertThat(result.totalCount()).isEqualTo(3);
    }

    @Test
    @DisplayName("마지막 페이지에서도 필터에 맞는 전체 개수를 유지한다")
    void 마지막_페이지에서도_필터에_맞는_전체_개수를_유지한다() {
        // given
        var request = new SearchMailScenarioRequest(Set.of(MailScenarioCategory.CLUB_MEMBER), null, 2L, 1);
        MailScenario scenario = MailScenario.builder().name("마지막")
                .category(MailScenarioCategory.CLUB_MEMBER).type(MailScenarioType.REJECT)
                .subjectTemplate("제목").bodyTemplate("본문").active(true).build();
        setField(scenario, "id", 1L);
        given(mailScenarioRepository.findScenarios(request, 2)).willReturn(List.of(scenario));
        given(mailScenarioRepository.countScenarios(request)).willReturn(3L);

        // when
        var result = mailScenarioService.searchScenarios(request);

        // then
        assertThat(result.content()).hasSize(1);
        assertThat(result.hasNext()).isFalse();
        assertThat(result.nextCursor()).isNull();
        assertThat(result.totalCount()).isEqualTo(3);
    }

    @Test
    @DisplayName("템플릿이 없으면 기본 조회 개수와 빈 목록을 반환한다")
    void 템플릿이_없으면_기본_조회_개수와_빈_목록을_반환한다() {
        // given
        var request = new SearchMailScenarioRequest(null, null, null, null);
        given(mailScenarioRepository.findScenarios(request, 31)).willReturn(List.of());

        // when
        var result = mailScenarioService.searchScenarios(request);

        // then
        assertThat(result.content()).isEmpty();
        assertThat(result.size()).isEqualTo(30);
        assertThat(result.hasNext()).isFalse();
        assertThat(result.nextCursor()).isNull();
        assertThat(result.totalCount()).isZero();
    }

    // ── getScenarioVariables ──────────────────────────────

    @Test
    @DisplayName("시나리오에서 사용할 시스템 변수 목록을 반환한다")
    void getScenarioVariables() {
        Long scenarioId = 1L;
        MailScenario scenario = MailScenario.builder()
                .name("불합격 통지")
                .category(MailScenarioCategory.CLUB_MEMBER)
                .type(MailScenarioType.REJECT)
                .subjectTemplate("subject")
                .bodyTemplate("body")
                .active(true)
                .build();

        given(mailScenarioRepository.findById(scenarioId)).willReturn(Optional.of(scenario));

        MailScenarioVariableResponse response = mailScenarioService.getScenarioVariables(scenarioId);

        assertThat(response.personalVariables()).containsExactly("name", "recruitment_name");
    }

    // ── createScenario ────────────────────────────────────

    @Test
    @DisplayName("시나리오를 정상적으로 생성한다")
    void createScenario() {
        MailScenarioRequest request = new MailScenarioRequest(
                "테스트 시나리오",
                MailScenarioCategory.MAKERS,
                MailScenarioType.FIRST_PASS,
                "제목",
                "본문",
                true);

        given(mailScenarioRepository.save(any())).willAnswer(invocation -> invocation.getArgument(0));

        MailScenarioResponse response = mailScenarioService.createScenario(request);

        assertThat(response.name()).isEqualTo("테스트 시나리오");
    }

    @Test
    void 사용자_변수가_포함된_템플릿은_등록할_수_없다() {
        // given
        MailScenarioRequest request = new MailScenarioRequest(
                "안내", MailScenarioCategory.GENERAL, MailScenarioType.ETC, "안내 제목", "안내 링크: {link}", true);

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
                .subjectTemplate("기존 제목")
                .bodyTemplate("본문")
                .build();

        MailScenarioRequest request = new MailScenarioRequest(
                "수정",
                MailScenarioCategory.GENERAL,
                MailScenarioType.ETC,
                "안녕", 
                "본문",
                true);

        given(mailScenarioRepository.findById(scenarioId)).willReturn(Optional.of(existing));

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
                .subjectTemplate("기존 제목")
                .bodyTemplate("기존 본문")
                .build();

        MailScenarioRequest request = new MailScenarioRequest(
                "수정",
                MailScenarioCategory.GENERAL,
                MailScenarioType.ETC,
                "안녕 {OLD_VAR}",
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

    @Test
    @DisplayName("선택한 메일 템플릿을 삭제하고 삭제 개수를 반환한다")
    void 선택한_메일_템플릿을_삭제하고_삭제_개수를_반환한다() {
        // given
        var request = new DeleteMailScenariosRequest(List.of(1L, 2L));
        List<MailScenario> scenarios = List.of(MailScenario.builder().name("첫 번째").build(),
                MailScenario.builder().name("두 번째").build());
        given(mailScenarioRepository.findAllById(request.scenarioIds())).willReturn(scenarios);

        // when
        int deletedCount = mailScenarioService.deleteScenarios(request);

        // then
        assertThat(deletedCount).isEqualTo(2);
        then(mailScenarioRepository).should().deleteAll(scenarios);
    }

    @Test
    @DisplayName("없는 템플릿은 건너뛰고 실제 삭제 개수를 반환한다")
    void 없는_템플릿은_건너뛰고_실제_삭제_개수를_반환한다() {
        // given
        var request = new DeleteMailScenariosRequest(List.of(1L, 2L));
        List<MailScenario> scenarios = List.of(MailScenario.builder().name("안내").build());
        given(mailScenarioRepository.findAllById(request.scenarioIds())).willReturn(scenarios);

        // when
        int deletedCount = mailScenarioService.deleteScenarios(request);

        // then
        assertThat(deletedCount).isEqualTo(1);
        then(mailScenarioRepository).should().deleteAll(scenarios);
    }

    @Test
    @DisplayName("삭제할 템플릿이 없으면 삭제 개수 0을 반환한다")
    void 삭제할_템플릿이_없으면_삭제_개수_0을_반환한다() {
        // given
        var request = new DeleteMailScenariosRequest(List.of(1L));
        given(mailScenarioRepository.findAllById(request.scenarioIds())).willReturn(List.of());

        // when & then
        assertThat(mailScenarioService.deleteScenarios(request)).isZero();
    }

    @Test
    @DisplayName("중복된 템플릿 ID가 포함되면 삭제하지 않는다")
    void 중복된_템플릿_ID가_포함되면_삭제하지_않는다() {
        // given
        var request = new DeleteMailScenariosRequest(List.of(1L, 1L));

        // when & then
        assertThatThrownBy(() -> mailScenarioService.deleteScenarios(request))
                .isInstanceOf(MailException.class)
                .extracting("errorCode").isEqualTo(MailErrorCode.DUPLICATE_SCENARIO_ID);
        then(mailScenarioRepository).shouldHaveNoInteractions();
    }

}
