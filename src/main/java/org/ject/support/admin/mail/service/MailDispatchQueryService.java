package org.ject.support.admin.mail.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.ject.support.admin.mail.domain.MailDispatchJob;
import org.ject.support.admin.mail.domain.MailDispatchTargetStatus;
import org.ject.support.admin.mail.dto.MailDispatchJobResponse;
import org.ject.support.admin.mail.dto.MailDispatchJobSearchCondition;
import org.ject.support.admin.mail.dto.MailDispatchTargetResponse;
import org.ject.support.admin.mail.exception.MailErrorCode;
import org.ject.support.admin.mail.exception.MailException;
import org.ject.support.admin.mail.repository.MailDispatchJobRepository;
import org.ject.support.admin.mail.repository.MailDispatchTargetRepository;
import org.ject.support.common.response.CursorPageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MailDispatchQueryService {

    private final MailDispatchJobRepository mailDispatchJobRepository;
    private final MailDispatchTargetRepository mailDispatchTargetRepository;

    // 전체 관리자의 발송 이력과 필터에 맞는 전체 개수를 커서 기반으로 조회
    public CursorPageResponse<MailDispatchJobResponse> searchJobs(MailDispatchJobSearchCondition condition) {
        int size = condition.getSizeOrDefault();
        List<MailDispatchJob> jobs = mailDispatchJobRepository.findJobs(condition, size + 1);
        boolean hasNext = jobs.size() > size;
        List<MailDispatchJob> pageContent = hasNext ? jobs.subList(0, size) : jobs;
        Long nextCursor = hasNext ? pageContent.get(pageContent.size() - 1).getId() : null;
        List<MailDispatchJobResponse> content = mailDispatchJobRepository.getJobResponses(
                pageContent.stream().map(MailDispatchJob::getId).toList());
        long totalCount = mailDispatchJobRepository.countJobs(condition);
        return CursorPageResponse.of(content, size, hasNext, nextCursor, totalCount);
    }

    // 등록자와 관계없이 발송 작업 상세 조회
    public MailDispatchJobResponse getJob(Long dispatchJobId) {
        return mailDispatchJobRepository.getJobResponses(List.of(dispatchJobId)).stream().findFirst()
                .orElseThrow(() -> new MailException(MailErrorCode.DISPATCH_JOB_NOT_FOUND));
    }

    // 등록자와 관계없이 수신자별 발송 결과 조회
    public Page<MailDispatchTargetResponse> searchTargets(Long dispatchJobId,
                                                        MailDispatchTargetStatus status,
                                                        Pageable pageable) {
        if (!mailDispatchJobRepository.existsById(dispatchJobId)) {
            throw new MailException(MailErrorCode.DISPATCH_JOB_NOT_FOUND);
        }
        return mailDispatchTargetRepository.findTargets(dispatchJobId, status, pageable);
    }
}
