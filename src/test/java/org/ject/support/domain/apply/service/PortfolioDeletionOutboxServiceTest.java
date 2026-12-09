package org.ject.support.domain.apply.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;

import java.util.List;
import org.ject.support.base.UnitTestSupport;
import org.ject.support.domain.apply.domain.PortfolioDeletionOutbox;
import org.ject.support.domain.apply.domain.PortfolioDeletionOutboxStatus;
import org.ject.support.domain.apply.repository.PortfolioDeletionOutboxRepository;
import org.ject.support.domain.file.exception.FileErrorCode;
import org.ject.support.domain.file.exception.FileException;
import org.ject.support.external.s3.S3Service;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;

class PortfolioDeletionOutboxServiceTest extends UnitTestSupport {

    @InjectMocks
    private PortfolioDeletionOutboxService service;
    @Mock
    private PortfolioDeletionOutboxRepository repository;
    @Mock
    private S3Service s3Service;

    @Test
    void 삭제된_포트폴리오_파일을_삭제_대기_상태로_기록한다() {
        // when
        service.createOutboxes(List.of("a.pdf", "b.pdf"));

        // then
        // 제네릭 클래스 리터럴이 없어 원시 타입으로 생성하며 saveAll 인자 타입과 일치해 안전
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<PortfolioDeletionOutbox>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        assertThat(captor.getValue()).extracting(PortfolioDeletionOutbox::getFileUrl, PortfolioDeletionOutbox::getStatus)
                .containsExactly(
                        tuple("a.pdf", PortfolioDeletionOutboxStatus.PENDING),
                        tuple("b.pdf", PortfolioDeletionOutboxStatus.PENDING));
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
}
