package org.ject.support.domain.recruit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.aspectj.lang.ProceedingJoinPoint;
import org.ject.support.base.UnitTestSupport;
import org.ject.support.common.data.redis.resilience.RedisCacheCircuitBreakerProvider;
import org.ject.support.common.exception.GlobalException;
import org.ject.support.common.util.PeriodAccessible;
import org.ject.support.domain.member.JobFamily;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class AccessPeriodVerifierTest extends UnitTestSupport {

    @InjectMocks
    AccessPeriodVerifier accessPeriodVerifier;

    @Mock
    ProceedingJoinPoint joinPoint;

    @Mock
    PeriodAccessible target;

    @Mock
    RedisTemplate<String, String> redisTemplate;

    @Mock
    ValueOperations<String, String> valueOperations;

    @Mock
    RedisCacheCircuitBreakerProvider circuitBreakerProvider;

    @Mock
    CircuitBreaker circuitBreaker;

    @Mock
    RecruitFlagService recruitFlagService;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        lenient().when(circuitBreakerProvider.get(anyString())).thenReturn(circuitBreaker);
        lenient().when(circuitBreaker.tryAcquirePermission()).thenReturn(true);
        lenient().when(target.recruitIdParameterIndex()).thenReturn(-1);
    }

    @Test
    void 모집_공고_식별자_플래그가_모집중이면_통과() throws Throwable {
        // given
        when(target.recruitIdParameterIndex()).thenReturn(1);
        when(joinPoint.getArgs()).thenReturn(new Object[]{1L, 10L});
        when(valueOperations.get("RECRUIT_FLAG:10")).thenReturn("true");
        when(joinPoint.proceed()).thenReturn("OK");

        // when
        Object result = accessPeriodVerifier.checkRecruitmentPeriod(joinPoint, target);

        // then
        assertThat(result).isEqualTo("OK");
    }

    @Test
    void 모집_공고_식별자_플래그가_모집중이_아니면_실패() {
        // given
        when(target.recruitIdParameterIndex()).thenReturn(1);
        when(joinPoint.getArgs()).thenReturn(new Object[]{1L, 10L});
        when(valueOperations.get("RECRUIT_FLAG:10")).thenReturn("false");

        // when, then
        assertThatThrownBy(() -> accessPeriodVerifier.checkRecruitmentPeriod(joinPoint, target))
                .isInstanceOf(GlobalException.class);
    }

    @Test
    void 모집_공고_식별자_플래그가_없어도_진행중인_공고면_통과() throws Throwable {
        // given
        when(target.recruitIdParameterIndex()).thenReturn(1);
        when(joinPoint.getArgs()).thenReturn(new Object[]{1L, 10L});
        when(valueOperations.get("RECRUIT_FLAG:10")).thenReturn(null);
        when(recruitFlagService.refreshRecruitFlag(10L)).thenReturn(true);
        when(joinPoint.proceed()).thenReturn("OK");

        // when
        Object result = accessPeriodVerifier.checkRecruitmentPeriod(joinPoint, target);

        // then
        assertThat(result).isEqualTo("OK");
    }

    @Test
    void 모집_공고_식별자_플래그가_없고_진행중인_공고가_아니면_실패() {
        // given
        when(target.recruitIdParameterIndex()).thenReturn(1);
        when(joinPoint.getArgs()).thenReturn(new Object[]{1L, 10L});
        when(valueOperations.get("RECRUIT_FLAG:10")).thenReturn(null);
        when(recruitFlagService.refreshRecruitFlag(10L)).thenReturn(false);

        // when, then
        assertThatThrownBy(() -> accessPeriodVerifier.checkRecruitmentPeriod(joinPoint, target))
                .isInstanceOf(GlobalException.class);
    }

    @Test
    void 모집_공고_식별자_인덱스의_파라미터가_Long이_아니면_실패() {
        // given
        when(target.recruitIdParameterIndex()).thenReturn(1);
        when(joinPoint.getArgs()).thenReturn(new Object[]{1L, "10"});

        // when, then
        assertThatThrownBy(() -> accessPeriodVerifier.checkRecruitmentPeriod(joinPoint, target))
                .isInstanceOf(GlobalException.class);
    }

    @Test
    void 하나의_직군이라도_모집중인_상태에서_permitAllJob이_true면_통과() throws Throwable {
        // given
        when(target.permitAllJob()).thenReturn(true); // 모든 직군에 대한 요청
        when(valueOperations.get(anyString())).thenReturn("false");
        when(valueOperations.get("RECRUIT_FLAG:FE")).thenReturn("true"); // 하나라도 모집중
        when(joinPoint.proceed()).thenReturn("OK");

        // when
        Object result = accessPeriodVerifier.checkRecruitmentPeriod(joinPoint, target);

        // then
        assertThat(result).isEqualTo("OK");
        verify(recruitFlagService, never()).refreshActiveJobFamilyFlags();
    }

    @Test
    void 직군_플래그가_없어도_진행중인_공고가_있으면_permitAllJob이_true면_통과() throws Throwable {
        // given
        when(target.permitAllJob()).thenReturn(true); // 모든 직군에 대한 요청
        when(recruitFlagService.refreshActiveJobFamilyFlags()).thenReturn(true);
        when(joinPoint.proceed()).thenReturn("OK");

        // when
        Object result = accessPeriodVerifier.checkRecruitmentPeriod(joinPoint, target);

        // then
        assertThat(result).isEqualTo("OK");
    }

    @Test
    void 모집중인_직군이_없는_상태에서_permitAllJob이_true이면_실패() {
        // given
        when(target.permitAllJob()).thenReturn(true); // 모든 직군에 대한 요청
        when(recruitFlagService.refreshActiveJobFamilyFlags()).thenReturn(false);

        // when, then
        assertThatThrownBy(() -> accessPeriodVerifier.checkRecruitmentPeriod(joinPoint, target))
                .isInstanceOf(GlobalException.class);
    }

    @Test
    void permitAllJob이_false인_상태에서_모집중인_직군을_파라미터로_전달하면_통과() throws Throwable {
        // given
        when(target.permitAllJob()).thenReturn(false);
        when(joinPoint.getArgs()).thenReturn(new Object[]{JobFamily.BE});
        when(valueOperations.get(anyString())).thenReturn("false");
        when(valueOperations.get("RECRUIT_FLAG:BE")).thenReturn("true");
        when(joinPoint.proceed()).thenReturn("OK");

        // when
        Object result = accessPeriodVerifier.checkRecruitmentPeriod(joinPoint, target);

        // then
        assertThat(result).isEqualTo("OK");
    }

    @Test
    void permitAllJob이_false인_상태에서_모집중이지_않은_직군을_파라미터로_전달하면_실패() {
        // given
        when(target.permitAllJob()).thenReturn(false);
        when(joinPoint.getArgs()).thenReturn(new Object[]{JobFamily.BE});
        when(valueOperations.get(anyString())).thenReturn("false");

        // when, then
        assertThatThrownBy(() -> accessPeriodVerifier.checkRecruitmentPeriod(joinPoint, target))
                .isInstanceOf(GlobalException.class);
    }

    @Test
    void permitAll이_false인데_JobFamily_파라미터_없으면_실패() {
        // given
        when(target.permitAllJob()).thenReturn(false);
        when(joinPoint.getArgs()).thenReturn(new Object[]{"string", 123}); // JobFamily 없음

        // when, then
        assertThatThrownBy(() -> accessPeriodVerifier.checkRecruitmentPeriod(joinPoint, target))
                .isInstanceOf(GlobalException.class);
    }
}
