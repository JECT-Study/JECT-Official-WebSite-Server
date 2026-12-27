package org.ject.support.admin.mail.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.stream.Stream;
import org.ject.support.admin.mail.dto.SendMailDispatchRequest;
import org.ject.support.common.util.Map2JsonSerializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class MailDispatchRequestFingerprintGeneratorTest {

    private final MailDispatchRequestFingerprintGenerator fingerprintGenerator =
            new MailDispatchRequestFingerprintGenerator(
                    new Map2JsonSerializer(new ObjectMapper()));

    @Test
    void 같은_절대_예약_시각은_시간대와_관계없이_같고_다른_시각과_즉시_발송은_구분한다() {
        // given
        SendMailDispatchRequest request = new SendMailDispatchRequest(2L, 1L, List.of(10L), "제목", null);
        var koreanTime = OffsetDateTime.parse("2099-10-07T10:00:00+09:00").toInstant();
        var utcTime = OffsetDateTime.parse("2099-10-07T01:00:00Z").toInstant();

        // when
        String scheduledFingerprint = fingerprintGenerator.generate(request, koreanTime);

        // then
        assertThat(scheduledFingerprint).isEqualTo(fingerprintGenerator.generate(request, utcTime))
                .isNotEqualTo(fingerprintGenerator.generate(request, koreanTime.plusSeconds(1)))
                .isNotEqualTo(fingerprintGenerator.generate(request));
    }

    @ParameterizedTest(name = "{0} 변경은 다른 요청으로 식별한다")
    @MethodSource("changedRequests")
    void 요청_필드가_달라지면_다른_fingerprint를_만든다(String field, SendMailDispatchRequest changedRequest) {
        // given
        SendMailDispatchRequest original = new SendMailDispatchRequest(
                2L, 1L, List.of(10L, 20L), "제목", null);

        // when
        String changedFingerprint = fingerprintGenerator.generate(changedRequest);

        // then
        assertThat(changedFingerprint).isNotEqualTo(fingerprintGenerator.generate(original));
    }

    @Test
    void 본문을_수정하지_않으면_기존_요청의_중복_판별값을_유지한다() {
        // given
        SendMailDispatchRequest request = new SendMailDispatchRequest(2L, 1L, List.of(10L, 20L), "제목", null);

        // when & then
        assertThat(fingerprintGenerator.generate(request))
                .isEqualTo("2c36e4c90bf6aef2bacaa2c09b98ee7c35b3af89a3606a844d7c02bb9df62145");
    }

    private static Stream<Arguments> changedRequests() {
        return Stream.of(
                Arguments.of("recruitId", new SendMailDispatchRequest(
                        3L, 1L, List.of(10L, 20L), "제목", null)),
                Arguments.of("scenarioId", new SendMailDispatchRequest(
                        2L, 3L, List.of(10L, 20L), "제목", null)),
                Arguments.of("applyIds", new SendMailDispatchRequest(
                        2L, 1L, List.of(10L, 30L), "제목", null)),
                Arguments.of("subjectOverride", new SendMailDispatchRequest(
                        2L, 1L, List.of(10L, 20L), "다른 제목", null)),
                Arguments.of("bodyOverride", new SendMailDispatchRequest(
                        2L, 1L, List.of(10L, 20L), "제목", "수정 본문")));
    }

    @Test
    @DisplayName("지원 ID 순서가 달라도 같은 fingerprint를 만든다")
    void 지원_ID_순서가_달라도_같은_fingerprint를_만든다() {
        // given
        SendMailDispatchRequest first = new SendMailDispatchRequest(
                2L, 1L, List.of(10L, 20L), "제목", null);
        SendMailDispatchRequest reordered = new SendMailDispatchRequest(
                2L, 1L, List.of(20L, 10L), "제목", null);

        // when
        String firstFingerprint = fingerprintGenerator.generate(first);
        String reorderedFingerprint = fingerprintGenerator.generate(reordered);

        // then
        assertThat(reorderedFingerprint).isEqualTo(firstFingerprint);
    }
}
