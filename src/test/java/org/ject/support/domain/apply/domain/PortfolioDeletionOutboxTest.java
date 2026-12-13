package org.ject.support.domain.apply.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PortfolioDeletionOutboxTest {

    private static final String FILE_URL = "https://cdn.ject.kr/1/portfolio.pdf_uuid";

    @Test
    @DisplayName("삭제 Outbox를 생성하면 대기 상태로 파일 URL이 저장된다")
    void 삭제_Outbox를_생성하면_대기_상태로_파일_URL이_저장된다() {
        // when
        PortfolioDeletionOutbox outbox = PortfolioDeletionOutbox.create(FILE_URL);

        // then
        assertThat(outbox.getFileUrl()).isEqualTo(FILE_URL);
        assertThat(outbox.getStatus()).isEqualTo(PortfolioDeletionOutboxStatus.PENDING);
        assertThat(outbox.getFailureReason()).isNull();
    }

    @Test
    @DisplayName("삭제 Outbox를 실패 후 삭제 완료로 변경하면 실패 사유가 제거된다")
    void 삭제_Outbox를_실패_후_삭제_완료로_변경하면_실패_사유가_제거된다() {
        // given
        PortfolioDeletionOutbox outbox = PortfolioDeletionOutbox.create(FILE_URL);
        outbox.markFailed("FILE-4");

        // when
        outbox.markDeleted();

        // then
        assertThat(outbox.getStatus()).isEqualTo(PortfolioDeletionOutboxStatus.DELETED);
        assertThat(outbox.getFailureReason()).isNull();
    }

    @Test
    @DisplayName("삭제 Outbox를 실패 상태와 실패 사유로 변경한다")
    void 삭제_Outbox를_실패_상태와_실패_사유로_변경한다() {
        // given
        PortfolioDeletionOutbox outbox = PortfolioDeletionOutbox.create(FILE_URL);

        // when
        outbox.markFailed("FILE-4");

        // then
        assertThat(outbox.getStatus()).isEqualTo(PortfolioDeletionOutboxStatus.FAILED);
        assertThat(outbox.getFailureReason()).isEqualTo("FILE-4");
    }

    @Test
    @DisplayName("삭제 Outbox를 실패 후 취소로 변경하면 사유가 제거된다")
    void 삭제_Outbox를_실패_후_취소로_변경하면_사유가_제거된다() {
        // given
        PortfolioDeletionOutbox outbox = PortfolioDeletionOutbox.create(FILE_URL);
        outbox.markFailed("FILE-4");

        // when
        outbox.markCancelled();

        // then
        assertThat(outbox.getStatus()).isEqualTo(PortfolioDeletionOutboxStatus.CANCELLED);
        assertThat(outbox.getFailureReason()).isNull();
    }
}
