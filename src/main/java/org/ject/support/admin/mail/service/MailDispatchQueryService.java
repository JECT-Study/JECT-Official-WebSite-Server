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

    // 관리자 본인의 발송 이력과 필터에 맞는 전체 개수를 커서 기반으로 조회
    public CursorPageResponse<MailDispatchJobResponse> searchJobs(Long requestedByAdminId,
                                                                MailDispatchJobSearchCondition condition) {
        int size = condition.getSizeOrDefault();
        List<MailDispatchJob> jobs = mailDispatchJobRepository.findJobs(requestedByAdminId, condition, size + 1);
        boolean hasNext = jobs.size() > size;
        List<MailDispatchJob> pageContent = hasNext ? jobs.subList(0, size) : jobs;
        Long nextCursor = hasNext ? pageContent.get(pageContent.size() - 1).getId() : null;
        List<MailDispatchJobResponse> content = pageContent.stream()
                .map(MailDispatchJobResponse::from)
                .toList();
        long totalCount = mailDispatchJobRepository.countJobs(requestedByAdminId, condition);
        return CursorPageResponse.of(content, size, hasNext, nextCursor, totalCount);
    }

    public MailDispatchJobResponse getJob(Long requestedByAdminId, Long dispatchJobId) {
        return MailDispatchJobResponse.from(findJob(requestedByAdminId, dispatchJobId));
    }

    public Page<MailDispatchTargetResponse> searchTargets(Long requestedByAdminId,
                                                            Long dispatchJobId,
                                                            MailDispatchTargetStatus status,
                                                            Pageable pageable) {
        findJob(requestedByAdminId, dispatchJobId);
        return mailDispatchTargetRepository.findTargets(dispatchJobId, status, pageable);
    }

    private MailDispatchJob findJob(Long requestedByAdminId, Long dispatchJobId) {
        return mailDispatchJobRepository.findByIdAndRequestedByAdminId(dispatchJobId, requestedByAdminId)
                .orElseThrow(() -> new MailException(MailErrorCode.DISPATCH_JOB_NOT_FOUND));
    }
}
