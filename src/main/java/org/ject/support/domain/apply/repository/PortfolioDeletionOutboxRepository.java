package org.ject.support.domain.apply.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.ject.support.domain.apply.domain.PortfolioDeletionOutbox;
import org.ject.support.domain.apply.domain.PortfolioDeletionOutboxStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PortfolioDeletionOutboxRepository extends JpaRepository<PortfolioDeletionOutbox, Long> {

    List<PortfolioDeletionOutbox> findAllByFileUrlInAndStatus(List<String> fileUrls, PortfolioDeletionOutboxStatus status);

    List<PortfolioDeletionOutbox> findAllByStatusInAndCreatedAtBefore(List<PortfolioDeletionOutboxStatus> statuses,
                                                                      LocalDateTime createdAt);

    @Query("select p.fileUrl from Portfolio p where p.fileUrl in :fileUrls")
    Set<String> findAttachedFileUrls(@Param("fileUrls") List<String> fileUrls);
}
