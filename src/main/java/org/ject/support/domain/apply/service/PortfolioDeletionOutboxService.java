package org.ject.support.domain.apply.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.ject.support.domain.apply.domain.PortfolioDeletionOutbox;
import org.ject.support.domain.apply.domain.PortfolioDeletionOutboxStatus;
import org.ject.support.domain.apply.repository.PortfolioDeletionOutboxRepository;
import org.ject.support.domain.file.exception.FileException;
import org.ject.support.external.s3.S3Service;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class PortfolioDeletionOutboxService {

    private final PortfolioDeletionOutboxRepository portfolioDeletionOutboxRepository;
    private final S3Service s3Service;

    // 포트폴리오 파일을 삭제 대기 상태로 기록
    @Transactional
    public void createOutboxes(Long applicantId, List<String> fileUrls) {
        portfolioDeletionOutboxRepository.saveAll(fileUrls.stream()
                .filter(fileUrl -> s3Service.isUploadedBy(applicantId, fileUrl))
                .map(PortfolioDeletionOutbox::create)
                .toList());
    }

    // 삭제 대기 중인 포트폴리오 파일을 삭제하고 결과 기록
    public void deletePortfolioFiles(List<String> fileUrls) {
        portfolioDeletionOutboxRepository.findAllByFileUrlInAndStatus(fileUrls, PortfolioDeletionOutboxStatus.PENDING)
                .forEach(this::deletePortfolioFile);
    }

    // 이벤트 처리에 실패했거나 처리되지 않은 파일을 다시 삭제
    public void retryPortfolioFileDeletions() {
        List<PortfolioDeletionOutbox> outboxes = portfolioDeletionOutboxRepository.findAllByStatusInAndCreatedAtBefore(
                List.of(PortfolioDeletionOutboxStatus.PENDING, PortfolioDeletionOutboxStatus.FAILED),
                LocalDateTime.now().minusHours(1));
        if (outboxes.isEmpty()) {
            return;
        }

        Set<String> attachedFileUrls = findAttachedFileUrls(outboxes);
        outboxes.forEach(outbox -> deleteUnlessAttached(outbox, attachedFileUrls));

        List<PortfolioDeletionOutbox> failedOutboxes = outboxes.stream()
                .filter(outbox -> outbox.getStatus() == PortfolioDeletionOutboxStatus.FAILED)
                .toList();
        if (!failedOutboxes.isEmpty()) {
            log.error("포트폴리오 파일 삭제 재시도 실패 outboxId={}, failedCount={}",
                    failedOutboxes.getFirst().getId(), failedOutboxes.size());
        }
    }

    // 삭제 대기 파일 중 다시 첨부된 파일 URL 조회
    private Set<String> findAttachedFileUrls(List<PortfolioDeletionOutbox> outboxes) {
        return portfolioDeletionOutboxRepository.findAttachedFileUrls(outboxes.stream()
                .map(PortfolioDeletionOutbox::getFileUrl)
                .toList());
    }

    // 다시 첨부된 파일은 삭제를 취소하고, 그 외 파일만 삭제
    private void deleteUnlessAttached(PortfolioDeletionOutbox outbox, Set<String> attachedFileUrls) {
        try {
            if (attachedFileUrls.contains(outbox.getFileUrl())) {
                outbox.markCancelled();
                portfolioDeletionOutboxRepository.save(outbox);
                return;
            }
            deletePortfolioFile(outbox);
        } catch (RuntimeException exception) {
            log.error("포트폴리오 삭제 재시도 실패 outboxId={}, errorType={}",
                    outbox.getId(), exception.getClass().getSimpleName());
        }
    }

    // S3 호출 동안 DB 연결을 점유하지 않도록 결과만 저장
    private void deletePortfolioFile(PortfolioDeletionOutbox outbox) {
        try {
            s3Service.deletePortfolio(outbox.getFileUrl());
            outbox.markDeleted();
        } catch (FileException e) {
            outbox.markFailed(e.getErrorCode().getCode());
        }
        portfolioDeletionOutboxRepository.save(outbox);
    }
}
