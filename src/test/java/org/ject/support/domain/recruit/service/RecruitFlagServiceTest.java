package org.ject.support.domain.recruit.service;

import org.ject.support.base.UnitTestSupport;
import org.ject.support.domain.member.JobFamily;
import org.ject.support.domain.recruit.domain.Recruit;
import org.ject.support.domain.recruit.domain.Semester;
import org.ject.support.domain.recruit.repository.RecruitRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RecruitFlagServiceTest extends UnitTestSupport {

    @InjectMocks
    RecruitFlagService recruitFlagService;

    @Mock
    RedisTemplate<String, String> redisTemplate;

    @Mock
    RecruitRepository recruitRepository;

    @Mock
    ValueOperations<String, String> valueOperations;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    void 모집_공고와_직군_기준_recruit_flag를_함께_세팅한다() {
        // given
        Recruit recruit = Recruit.builder()
                .id(1L)
                .semester(Semester.builder().id(1L).name("1기").build())
                .jobFamily(JobFamily.BE)
                .startDate(LocalDateTime.now().minusDays(1))
                .endDate(LocalDateTime.now().plusDays(1))
                .build();
        when(recruitRepository.findLatestActiveRecruitEndDateByJobFamily(eq(JobFamily.BE), any(LocalDateTime.class)))
                .thenReturn(recruit.getEndDate());

        // when
        recruitFlagService.setRecruitFlag(recruit);

        // then
        verify(valueOperations).set(eq("RECRUIT_FLAG:1"), eq("true"), any(Duration.class));
        verify(valueOperations).set(eq("RECRUIT_FLAG:BE"), eq("true"), any(Duration.class));
    }

    @Test
    void 종료된_모집은_recruit_flag를_세팅하지_않는다() {
        // given
        Recruit recruit = Recruit.builder()
                .id(1L)
                .semester(Semester.builder().id(1L).name("1기").build())
                .jobFamily(JobFamily.BE)
                .startDate(LocalDateTime.now().minusDays(2))
                .endDate(LocalDateTime.now().minusDays(1))
                .build();

        // when
        recruitFlagService.setRecruitFlag(recruit);

        // then
        verify(valueOperations, never()).set(any(), any(), any(Duration.class));
    }

    @Test
    void 모집_공고_flag와_직군_flag를_무효화한다() {
        // given
        when(recruitRepository.findLatestActiveRecruitEndDateByJobFamily(eq(JobFamily.BE), any(LocalDateTime.class)))
                .thenReturn(null);

        // when
        recruitFlagService.deleteRecruitFlag(1L, JobFamily.BE);

        // then
        verify(valueOperations).set(eq("RECRUIT_FLAG:BE"), eq("false"), any(Duration.class));
        verify(valueOperations).set(eq("RECRUIT_FLAG:1"), eq("false"), any(Duration.class));
    }

    @Test
    void 같은_직군의_다른_활성_공고가_남아있으면_직군_recruit_flag를_유지한다() {
        // given
        when(recruitRepository.findLatestActiveRecruitEndDateByJobFamily(eq(JobFamily.BE), any(LocalDateTime.class)))
                .thenReturn(LocalDateTime.now().plusDays(2));

        // when
        recruitFlagService.deleteRecruitFlag(1L, JobFamily.BE);

        // then
        verify(valueOperations).set(eq("RECRUIT_FLAG:1"), eq("false"), any(Duration.class));
        verify(valueOperations).set(eq("RECRUIT_FLAG:BE"), eq("true"), any(Duration.class));
    }

    @Test
    void 직군_flag가_true이면_true를_반환한다() {
        // given
        when(valueOperations.get("RECRUIT_FLAG:BE")).thenReturn("true");

        // when
        boolean recruiting = recruitFlagService.isRecruiting(JobFamily.BE);

        // then
        assertThat(recruiting).isTrue();
    }

    @Test
    void 직군_flag가_false이면_false를_반환한다() {
        // given
        when(valueOperations.get("RECRUIT_FLAG:BE")).thenReturn("false");

        // when
        boolean recruiting = recruitFlagService.isRecruiting(JobFamily.BE);

        // then
        assertThat(recruiting).isFalse();
    }

    @Test
    void 직군_flag가_없으면_false를_반환한다() {
        // given
        when(valueOperations.get("RECRUIT_FLAG:BE")).thenReturn(null);

        // when
        boolean recruiting = recruitFlagService.isRecruiting(JobFamily.BE);

        // then
        assertThat(recruiting).isFalse();
    }

    @Test
    void 모집_공고_flag가_true이면_진행중인_공고를_조회하지_않고_true를_반환한다() {
        // given
        when(valueOperations.get("RECRUIT_FLAG:1")).thenReturn("true");

        // when
        boolean recruiting = recruitFlagService.isRecruitingWithFallback(1L);

        // then
        assertThat(recruiting).isTrue();
        verifyNoInteractions(recruitRepository);
    }

    @Test
    void 모집_공고_flag가_있으면_진행중인_공고를_조회하지_않고_flag_값을_반환한다() {
        // given
        when(valueOperations.get("RECRUIT_FLAG:1")).thenReturn("false");

        // when
        boolean recruiting = recruitFlagService.isRecruitingWithFallback(1L);

        // then
        assertThat(recruiting).isFalse();
        verifyNoInteractions(recruitRepository);
    }

    @Test
    void 모집_공고_flag가_없어도_진행중인_공고면_true를_반환한다() {
        // given
        Recruit recruit = Recruit.builder()
                .id(1L)
                .semester(Semester.builder().id(1L).name("1기").build())
                .jobFamily(JobFamily.BE)
                .startDate(LocalDateTime.now().minusDays(1))
                .endDate(LocalDateTime.now().plusDays(1))
                .build();
        when(valueOperations.get("RECRUIT_FLAG:1")).thenReturn(null);
        when(recruitRepository.findActiveRecruitById(eq(1L), any(LocalDateTime.class))).thenReturn(recruit);
        when(valueOperations.setIfAbsent(eq("RECRUIT_FLAG:1"), eq("true"), any(Duration.class))).thenReturn(true);

        // when
        boolean recruiting = recruitFlagService.isRecruitingWithFallback(1L);

        // then
        assertThat(recruiting).isTrue();
    }

    @Test
    void 모집_공고_flag가_없고_진행중인_공고가_아니면_false를_반환한다() {
        // given
        when(valueOperations.get("RECRUIT_FLAG:1")).thenReturn(null);
        when(recruitRepository.findActiveRecruitById(eq(1L), any(LocalDateTime.class))).thenReturn(null);

        // when
        boolean recruiting = recruitFlagService.isRecruitingWithFallback(1L);

        // then
        assertThat(recruiting).isFalse();
    }

    @Test
    void 진행중인_공고가_없으면_모집_공고_flag를_갱신하지_않고_false를_반환한다() {
        // given
        when(recruitRepository.findActiveRecruitById(eq(1L), any(LocalDateTime.class))).thenReturn(null);

        // when
        boolean refreshed = recruitFlagService.refreshRecruitFlag(1L);

        // then
        assertThat(refreshed).isFalse();
        verifyNoInteractions(redisTemplate);
    }

    @Test
    void 진행중인_공고가_있으면_모집_공고_flag를_갱신하고_true를_반환한다() {
        // given
        Recruit recruit = Recruit.builder()
                .id(1L)
                .semester(Semester.builder().id(1L).name("1기").build())
                .jobFamily(JobFamily.BE)
                .startDate(LocalDateTime.now().minusDays(1))
                .endDate(LocalDateTime.now().plusDays(1))
                .build();
        when(recruitRepository.findActiveRecruitById(eq(1L), any(LocalDateTime.class))).thenReturn(recruit);
        when(valueOperations.setIfAbsent(eq("RECRUIT_FLAG:1"), eq("true"), any(Duration.class))).thenReturn(true);

        // when
        boolean refreshed = recruitFlagService.refreshRecruitFlag(1L);

        // then
        assertThat(refreshed).isTrue();
        verify(valueOperations).setIfAbsent(eq("RECRUIT_FLAG:1"), eq("true"), any(Duration.class));
    }

    @Test
    void 진행중인_공고가_있으면_직군_flag만_갱신하고_true를_반환한다() {
        // given
        Recruit recruit = Recruit.builder()
                .id(1L)
                .semester(Semester.builder().id(1L).name("1기").build())
                .jobFamily(JobFamily.BE)
                .startDate(LocalDateTime.now().minusDays(1))
                .endDate(LocalDateTime.now().plusDays(1))
                .build();
        when(recruitRepository.findActiveRecruits(any(LocalDateTime.class))).thenReturn(List.of(recruit));
        when(recruitRepository.findLatestActiveRecruitEndDateByJobFamily(eq(JobFamily.BE), any(LocalDateTime.class)))
                .thenReturn(recruit.getEndDate());
        when(valueOperations.setIfAbsent(eq("RECRUIT_FLAG:BE"), eq("true"), any(Duration.class))).thenReturn(true);

        // when
        boolean refreshed = recruitFlagService.refreshActiveJobFamilyFlags();

        // then
        assertThat(refreshed).isTrue();
        verify(valueOperations).setIfAbsent(eq("RECRUIT_FLAG:BE"), eq("true"), any(Duration.class));
        verify(valueOperations, never()).set(eq("RECRUIT_FLAG:1"), any(), any(Duration.class));
    }

    @Test
    void 캐시_미스로_조회한_직군의_마지막_공고가_삭제되면_이전_결과로_직군_플래그를_덮어쓰지_않는다() {
        // given
        Recruit recruit = Recruit.builder()
                .id(1L)
                .semester(Semester.builder().id(1L).name("1기").build())
                .jobFamily(JobFamily.BE)
                .startDate(LocalDateTime.now().minusDays(1))
                .endDate(LocalDateTime.now().plusDays(1))
                .build();
        when(recruitRepository.findActiveRecruits(any(LocalDateTime.class))).thenReturn(List.of(recruit));
        when(recruitRepository.findLatestActiveRecruitEndDateByJobFamily(eq(JobFamily.BE), any(LocalDateTime.class)))
                .thenAnswer(invocation -> {
                    recruitFlagService.deleteRecruitFlag(1L, JobFamily.BE);
                    return recruit.getEndDate();
                })
                .thenReturn(null);

        // when
        boolean refreshed = recruitFlagService.refreshActiveJobFamilyFlags();

        // then
        assertThat(refreshed).isFalse();
        InOrder inOrder = inOrder(valueOperations);
        inOrder.verify(valueOperations).set(eq("RECRUIT_FLAG:BE"), eq("false"), any(Duration.class));
        inOrder.verify(valueOperations).setIfAbsent(eq("RECRUIT_FLAG:BE"), eq("true"), any(Duration.class));
        verify(valueOperations, never()).set(eq("RECRUIT_FLAG:BE"), eq("true"), any(Duration.class));
    }

    @Test
    void 캐시_미스로_조회한_공고가_삭제되면_이전_결과로_플래그를_덮어쓰지_않는다() {
        // given
        Recruit recruit = Recruit.builder()
                .id(1L)
                .semester(Semester.builder().id(1L).name("1기").build())
                .jobFamily(JobFamily.BE)
                .startDate(LocalDateTime.now().minusDays(1))
                .endDate(LocalDateTime.now().plusDays(1))
                .build();
        when(recruitRepository.findActiveRecruitById(eq(1L), any(LocalDateTime.class)))
                .thenAnswer(invocation -> {
                    recruitFlagService.deleteRecruitFlag(1L, JobFamily.BE);
                    return recruit;
                });

        // when
        boolean refreshed = recruitFlagService.refreshRecruitFlag(1L);

        // then
        assertThat(refreshed).isFalse();
        InOrder inOrder = inOrder(valueOperations);
        inOrder.verify(valueOperations).set(eq("RECRUIT_FLAG:1"), eq("false"), any(Duration.class));
        inOrder.verify(valueOperations).setIfAbsent(eq("RECRUIT_FLAG:1"), eq("true"), any(Duration.class));
        verify(valueOperations, never()).set(eq("RECRUIT_FLAG:1"), eq("true"), any(Duration.class));
    }
}
