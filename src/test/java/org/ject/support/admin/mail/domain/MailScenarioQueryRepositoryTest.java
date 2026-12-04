package org.ject.support.admin.mail.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.util.ReflectionTestUtils.setField;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.ject.support.admin.mail.dto.SearchMailScenarioRequest;
import org.ject.support.testconfig.QueryDslTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@Import({QueryDslTestConfig.class, MailScenarioQueryRepositoryImpl.class})
@DataJpaTest
class MailScenarioQueryRepositoryTest {

    @Autowired
    private MailScenarioRepository mailScenarioRepository;

    @Test
    void 구분과_타입으로_메일_템플릿을_필터링한다() {
        // given
        mailScenarioRepository.saveAll(List.of(
                scenario("일반 구성원 불합격", MailScenarioCategory.CLUB_MEMBER, MailScenarioType.REJECT, 1),
                scenario("일반 구성원 합격", MailScenarioCategory.CLUB_MEMBER, MailScenarioType.FIRST_PASS, 2),
                scenario("메이커스 불합격", MailScenarioCategory.MAKERS, MailScenarioType.REJECT, 3)
        ));

        // when
        List<MailScenario> categoryResult = mailScenarioRepository.findScenarios(
                new SearchMailScenarioRequest(Set.of(MailScenarioCategory.CLUB_MEMBER), null, null, 10), 10);
        List<MailScenario> typeResult = mailScenarioRepository.findScenarios(
                new SearchMailScenarioRequest(null, Set.of(MailScenarioType.REJECT), null, 10), 10);
        List<MailScenario> combinedResult = mailScenarioRepository.findScenarios(
                new SearchMailScenarioRequest(Set.of(MailScenarioCategory.CLUB_MEMBER), Set.of(MailScenarioType.REJECT), null, 10),
                10);

        // then
        assertThat(categoryResult).extracting(MailScenario::getName)
                .containsExactlyInAnyOrder("일반 구성원 불합격", "일반 구성원 합격");
        assertThat(typeResult).extracting(MailScenario::getName)
                .containsExactlyInAnyOrder("일반 구성원 불합격", "메이커스 불합격");
        assertThat(combinedResult).extracting(MailScenario::getName)
                .containsExactly("일반 구성원 불합격");
    }

    @Test
    void 등록일_내림차순으로_커서를_조회한다() {
        // given
        mailScenarioRepository.saveAll(List.of(
                scenario("첫 번째", MailScenarioCategory.GENERAL, MailScenarioType.ETC, 1),
                scenario("두 번째", MailScenarioCategory.GENERAL, MailScenarioType.ETC, 2),
                scenario("세 번째", MailScenarioCategory.GENERAL, MailScenarioType.ETC, 2)
        ));

        // when
        List<MailScenario> result = mailScenarioRepository.findScenarios(
                new SearchMailScenarioRequest(null, null, null, 2), 2);

        // then
        assertThat(result).extracting(MailScenario::getName)
                .containsExactly("세 번째", "두 번째");
        assertThat(result.get(0).getId())
                .isGreaterThan(result.get(1).getId());
        List<MailScenario> next = mailScenarioRepository.findScenarios(
                new SearchMailScenarioRequest(null, null, result.get(1).getId(), 2), 2);
        assertThat(next).extracting(MailScenario::getName).containsExactly("첫 번째");
        assertThat(mailScenarioRepository.countScenarios(
                new SearchMailScenarioRequest(null, null, result.get(1).getId(), 2))).isEqualTo(3);
    }

    @Test
    void 여러_구분과_타입의_교집합을_조회하고_전체_개수를_반환한다() {
        // given
        mailScenarioRepository.saveAll(List.of(
                scenario("일반 구성원 불합격", MailScenarioCategory.CLUB_MEMBER, MailScenarioType.REJECT, 1),
                scenario("메이커스 최종 합격", MailScenarioCategory.MAKERS, MailScenarioType.FINAL_PASS, 2),
                scenario("일반 구성원 1차 합격", MailScenarioCategory.CLUB_MEMBER, MailScenarioType.FIRST_PASS, 3),
                scenario("서포터즈 불합격", MailScenarioCategory.SUPPORTERS, MailScenarioType.REJECT, 4)
        ));
        SearchMailScenarioRequest request = new SearchMailScenarioRequest(
                Set.of(MailScenarioCategory.CLUB_MEMBER, MailScenarioCategory.MAKERS),
                Set.of(MailScenarioType.REJECT, MailScenarioType.FINAL_PASS), null, 1);

        // when
        List<MailScenario> first = mailScenarioRepository.findScenarios(request, 1);
        List<MailScenario> second = mailScenarioRepository.findScenarios(
                new SearchMailScenarioRequest(request.category(), request.type(), first.get(0).getId(), 1), 1);

        // then
        assertThat(first).extracting(MailScenario::getName).containsExactly("메이커스 최종 합격");
        assertThat(second).extracting(MailScenario::getName).containsExactly("일반 구성원 불합격");
        assertThat(mailScenarioRepository.countScenarios(request)).isEqualTo(2);
        assertThat(mailScenarioRepository.countScenarios(
                new SearchMailScenarioRequest(request.category(), request.type(), first.get(0).getId(), 1)))
                .isEqualTo(2);
    }

    @Test
    void 빈_필터는_조건을_적용하지_않는다() {
        // given
        mailScenarioRepository.saveAll(List.of(
                scenario("일반 구성원", MailScenarioCategory.CLUB_MEMBER, MailScenarioType.FIRST_PASS, 1),
                scenario("메이커스", MailScenarioCategory.MAKERS, MailScenarioType.ETC, 2)
        ));

        // when
        List<MailScenario> result = mailScenarioRepository.findScenarios(
                new SearchMailScenarioRequest(Set.of(), Set.of(), null, 10), 10);

        // then
        assertThat(result).extracting(MailScenario::getName).containsExactly("메이커스", "일반 구성원");
        assertThat(mailScenarioRepository.countScenarios(
                new SearchMailScenarioRequest(Set.of(), Set.of(), null, 10))).isEqualTo(2);
    }

    private MailScenario scenario(String name,
                                  MailScenarioCategory category,
                                  MailScenarioType type,
                                  int day) {
        MailScenario scenario = MailScenario.builder()
                .name(name)
                .category(category)
                .type(type)
                .scenarioCode(name)
                .subjectTemplate("제목")
                .bodyTemplate("본문")
                .active(true)
                .build();
        setField(scenario, "createdAt", LocalDateTime.of(2026, 1, day, 0, 0));
        return scenario;
    }
}
