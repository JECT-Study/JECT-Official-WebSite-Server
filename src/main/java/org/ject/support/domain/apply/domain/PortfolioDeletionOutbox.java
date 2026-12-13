package org.ject.support.domain.apply.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.ject.support.domain.base.BaseTimeEntity;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "portfolio_deletion_outbox")
public class PortfolioDeletionOutbox extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "file_url", nullable = false, length = 2083)
    private String fileUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PortfolioDeletionOutboxStatus status;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Version
    private Long version;

    private PortfolioDeletionOutbox(String fileUrl) {
        this.fileUrl = fileUrl;
        this.status = PortfolioDeletionOutboxStatus.PENDING;
    }

    public static PortfolioDeletionOutbox create(String fileUrl) {
        return new PortfolioDeletionOutbox(fileUrl);
    }

    public void markDeleted() {
        status = PortfolioDeletionOutboxStatus.DELETED;
        failureReason = null;
    }

    public void markFailed(String failureReason) {
        status = PortfolioDeletionOutboxStatus.FAILED;
        this.failureReason = failureReason;
    }

    public void markCancelled() {
        status = PortfolioDeletionOutboxStatus.CANCELLED;
        failureReason = null;
    }
}
