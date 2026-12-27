package org.ject.support.domain.apply.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.LocalDateTime;
import java.util.List;
import org.ject.support.base.UnitTestSupport;
import org.ject.support.domain.apply.domain.PortfolioDeletionOutbox;
import org.ject.support.domain.apply.domain.PortfolioDeletionOutboxStatus;
import org.ject.support.domain.apply.repository.ApplicationFormRepository;
import org.ject.support.domain.apply.repository.PortfolioDeletionOutboxRepository;
import org.ject.support.domain.file.exception.FileErrorCode;
import org.ject.support.domain.file.exception.FileException;
import org.ject.support.external.s3.S3Service;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;

class PortfolioDeletionOutboxServiceTest extends UnitTestSupport {

    @InjectMocks
    private PortfolioDeletionOutboxService service;
    @Mock
    private PortfolioDeletionOutboxRepository repository;
    @Mock
    private ApplicationFormRepository applicationFormRepository;
    @Mock
    private S3Service s3Service;
    @Captor
    private ArgumentCaptor<List<PortfolioDeletionOutbox>> captor;

    @Test
    void 삭제된_포트폴리오_파일을_삭제_대기_상태로_기록한다() {
        // given
        given(s3Service.isUploadedBy(1L, "a.pdf")).willReturn(true);
        given(s3Service.isUploadedBy(1L, "b.pdf")).willReturn(true);

        // when
        service.createOutboxes(1L, List.of("a.pdf", "b.pdf"));

        // then
        verify(repository).saveAll(captor.capture());
        assertThat(captor.getValue()).extracting(PortfolioDeletionOutbox::getFileUrl, PortfolioDeletionOutbox::getStatus)
                .containsExactly(
                        tuple("a.pdf", PortfolioDeletionOutboxStatus.PENDING),
                        tuple("b.pdf", PortfolioDeletionOutboxStatus.PENDING));
    }

    @Test
    void 다른_지원자의_파일은_대기_상태로_기록하지_않는다() {
        // given
        given(s3Service.isUploadedBy(1L, "a.pdf")).willReturn(true);
        given(s3Service.isUploadedBy(1L, "b.pdf")).willReturn(false);

        // when
        service.createOutboxes(1L, List.of("a.pdf", "b.pdf"));

        // then
        verify(repository).saveAll(captor.capture());
        assertThat(captor.getValue()).extracting(PortfolioDeletionOutbox::getFileUrl)
                .containsExactly("a.pdf");
    }

    @Test
    void S3_삭제에_성공하면_삭제_완료로_기록한다() {
        // given
        PortfolioDeletionOutbox outbox = PortfolioDeletionOutbox.create("a.pdf");
        given(repository.findAllByFileUrlInAndStatus(List.of("a.pdf"), PortfolioDeletionOutboxStatus.PENDING))
                .willReturn(List.of(outbox));

        // when
        service.deletePortfolioFiles(List.of("a.pdf"));

        // then
        assertThat(outbox.getStatus()).isEqualTo(PortfolioDeletionOutboxStatus.DELETED);
        assertThat(outbox.getFailureReason()).isNull();
        verify(repository).save(outbox);
    }

    @Test
    void S3_삭제에_실패한_파일만_실패로_기록하고_나머지는_계속_삭제한다() {
        // given
        PortfolioDeletionOutbox failed = PortfolioDeletionOutbox.create("fail.pdf");
        PortfolioDeletionOutbox deleted = PortfolioDeletionOutbox.create("ok.pdf");
        List<String> fileUrls = List.of("fail.pdf", "ok.pdf");
        given(repository.findAllByFileUrlInAndStatus(fileUrls, PortfolioDeletionOutboxStatus.PENDING))
                .willReturn(List.of(failed, deleted));
        willThrow(new FileException(FileErrorCode.FILE_DELETE_FAILURE)).given(s3Service).deletePortfolio("fail.pdf");

        // when
        service.deletePortfolioFiles(fileUrls);

        // then
        assertThat(failed.getStatus()).isEqualTo(PortfolioDeletionOutboxStatus.FAILED);
        assertThat(failed.getFailureReason()).isEqualTo(FileErrorCode.FILE_DELETE_FAILURE.getCode());
        assertThat(deleted.getStatus()).isEqualTo(PortfolioDeletionOutboxStatus.DELETED);
        verify(repository).save(failed);
        verify(repository).save(deleted);
    }

    @Test
    void 다른_지원서가_참조하는_파일은_삭제하지_않고_취소로_기록한다() {
        // given
        PortfolioDeletionOutbox outbox = PortfolioDeletionOutbox.create("shared.pdf");
        given(repository.findAllByFileUrlInAndStatus(List.of("shared.pdf"), PortfolioDeletionOutboxStatus.PENDING))
                .willReturn(List.of(outbox));
        given(applicationFormRepository.existsByPortfoliosFileUrl("shared.pdf")).willReturn(true);

        // when
        service.deletePortfolioFiles(List.of("shared.pdf"));

        // then
        assertThat(outbox.getStatus()).isEqualTo(PortfolioDeletionOutboxStatus.CANCELLED);
        verify(s3Service, never()).deletePortfolio("shared.pdf");
        verify(repository).save(outbox);
    }

    @Test
    void 재시도하면_대기하거나_실패한_파일을_다시_삭제한다() {
        // given
        PortfolioDeletionOutbox pending = PortfolioDeletionOutbox.create("pending.pdf");
        PortfolioDeletionOutbox failed = PortfolioDeletionOutbox.create("failed.pdf");
        failed.markFailed(FileErrorCode.FILE_DELETE_FAILURE.getCode());
        given(repository.findAllByStatusInAndCreatedAtBefore(
                eq(List.of(PortfolioDeletionOutboxStatus.PENDING, PortfolioDeletionOutboxStatus.FAILED)),
                any(LocalDateTime.class)))
                .willReturn(List.of(pending, failed));

        // when
        service.retryPortfolioFileDeletions();

        // then
        assertThat(pending.getStatus()).isEqualTo(PortfolioDeletionOutboxStatus.DELETED);
        assertThat(failed.getStatus()).isEqualTo(PortfolioDeletionOutboxStatus.DELETED);
        assertThat(failed.getFailureReason()).isNull();
        verify(repository).save(pending);
        verify(repository).save(failed);
    }

    @Test
    void 재시도에도_S3_삭제에_실패하면_상태를_남긴다() {
        // given
        PortfolioDeletionOutbox failed = PortfolioDeletionOutbox.create("fail.pdf");
        given(repository.findAllByStatusInAndCreatedAtBefore(any(), any()))
                .willReturn(List.of(failed));
        willThrow(new FileException(FileErrorCode.FILE_DELETE_FAILURE)).given(s3Service).deletePortfolio("fail.pdf");

        // when
        service.retryPortfolioFileDeletions();

        // then
        assertThat(failed.getStatus()).isEqualTo(PortfolioDeletionOutboxStatus.FAILED);
        assertThat(failed.getFailureReason()).isEqualTo(FileErrorCode.FILE_DELETE_FAILURE.getCode());
        verify(repository).save(failed);
    }

    @Test
    void 다시_첨부된_파일은_삭제하지_않고_취소로_기록한다() {
        // given
        PortfolioDeletionOutbox attached = PortfolioDeletionOutbox.create("attached.pdf");
        attached.markFailed(FileErrorCode.FILE_DELETE_FAILURE.getCode());
        PortfolioDeletionOutbox detached = PortfolioDeletionOutbox.create("detached.pdf");
        detached.markFailed(FileErrorCode.FILE_DELETE_FAILURE.getCode());
        given(repository.findAllByStatusInAndCreatedAtBefore(any(), any()))
                .willReturn(List.of(attached, detached));
        given(applicationFormRepository.existsByPortfoliosFileUrl("attached.pdf")).willReturn(true);

        // when
        service.retryPortfolioFileDeletions();

        // then
        assertThat(attached.getStatus()).isEqualTo(PortfolioDeletionOutboxStatus.CANCELLED);
        assertThat(detached.getStatus()).isEqualTo(PortfolioDeletionOutboxStatus.DELETED);
        verify(s3Service, never()).deletePortfolio("attached.pdf");
        verify(s3Service).deletePortfolio("detached.pdf");
        verify(repository).save(attached);
        verify(repository).save(detached);
    }

    @Test
    void 재시도_중_저장이_실패해도_나머지_파일은_계속_처리한다() {
        // given
        PortfolioDeletionOutbox broken = PortfolioDeletionOutbox.create("broken.pdf");
        PortfolioDeletionOutbox next = PortfolioDeletionOutbox.create("next.pdf");
        given(repository.findAllByStatusInAndCreatedAtBefore(any(), any()))
                .willReturn(List.of(broken, next));
        willThrow(new IllegalStateException()).given(repository).save(broken);

        // when
        service.retryPortfolioFileDeletions();

        // then
        assertThat(next.getStatus()).isEqualTo(PortfolioDeletionOutboxStatus.DELETED);
        verify(s3Service).deletePortfolio("next.pdf");
        verify(repository).save(next);
    }
}
