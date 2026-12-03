package org.ject.support.domain.recruit.service;

import lombok.RequiredArgsConstructor;
import org.ject.support.domain.member.JobFamily;
import org.ject.support.domain.recruit.domain.Recruit;
import org.ject.support.domain.recruit.repository.RecruitRepository;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.ject.support.domain.recruit.dto.Constants.RECRUIT_FLAG_PREFIX;

@Service
@RequiredArgsConstructor
public class RecruitFlagService {

    // 지연된 요청 차단을 위한 무효화 값 유지 시간
    private static final Duration FLAG_INVALIDATION_TTL = Duration.ofMinutes(2);

    private final RedisTemplate<String, String> redisTemplate;
    private final RecruitRepository recruitRepository;

    public void setRecruitFlag(Recruit recruit) {
        Duration timeToLive = Duration.between(LocalDateTime.now(), recruit.getEndDate());
        if (timeToLive.isZero() || timeToLive.isNegative()) {
            return;
        }

        if (recruit.getId() != null) {
            redisTemplate.opsForValue().set(getRecruitFlagKey(recruit.getId()), Boolean.TRUE.toString(), timeToLive);
        }
        refreshJobFamilyFlag(recruit.getJobFamily());
    }

    public void deleteRecruitFlag(Long recruitId, JobFamily jobFamily) {
        // 모집 플래그가 재활성화되지 않도록 무효화 값 유지
        if (recruitId != null) {
            redisTemplate.opsForValue().set(getRecruitFlagKey(recruitId), Boolean.FALSE.toString(), FLAG_INVALIDATION_TTL);
        }
        refreshJobFamilyFlag(jobFamily);
    }

    void refreshJobFamilyFlag(JobFamily jobFamily) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime latestEndDate = recruitRepository.findLatestActiveRecruitEndDateByJobFamily(jobFamily, now);
        if (latestEndDate == null) {
            redisTemplate.delete(getRecruitFlagKey(jobFamily));
            return;
        }

        Duration timeToLive = Duration.between(now, latestEndDate);
        if (timeToLive.isZero() || timeToLive.isNegative()) {
            redisTemplate.delete(getRecruitFlagKey(jobFamily));
            return;
        }

        redisTemplate.opsForValue().set(getRecruitFlagKey(jobFamily), Boolean.TRUE.toString(), timeToLive);
    }

    // 진행 중인 공고 모집 flag 갱신 및 모집 여부 반환
    boolean refreshRecruitFlag(Long recruitId) {
        Recruit recruit = recruitRepository.findActiveRecruitById(recruitId, LocalDateTime.now());
        if (recruit == null) {
            return false;
        }

        Duration timeToLive = Duration.between(LocalDateTime.now(), recruit.getEndDate());
        if (timeToLive.isZero() || timeToLive.isNegative()) {
            return false;
        }

        String key = getRecruitFlagKey(recruitId);
        Boolean restored = redisTemplate.opsForValue().setIfAbsent(key, Boolean.TRUE.toString(), timeToLive);
        if (Boolean.TRUE.equals(restored)) {
            return true;
        }

        // 복구 경합 시, 모집 상태 확인
        return Boolean.parseBoolean(redisTemplate.opsForValue().get(key));
    }

    // 진행 중인 공고의 직군 flag 갱신 및 모집 여부 반환
    boolean refreshActiveJobFamilyFlags() {
        List<Recruit> recruits = recruitRepository.findActiveRecruits(LocalDateTime.now());
        recruits.stream()
                .map(Recruit::getJobFamily)
                .distinct()
                .forEach(this::refreshJobFamilyFlag);
        return !recruits.isEmpty();
    }

    private String getRecruitFlagKey(Long recruitId) {
        return String.format("%s%s", RECRUIT_FLAG_PREFIX, recruitId);
    }

    private String getRecruitFlagKey(JobFamily jobFamily) {
        return String.format("%s%s", RECRUIT_FLAG_PREFIX, jobFamily.name());
    }
}
