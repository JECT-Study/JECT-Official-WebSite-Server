package org.ject.support.domain.apply.repository;

import java.util.List;
import org.ject.support.domain.apply.domain.PortfolioDeletionOutbox;
import org.ject.support.domain.apply.domain.PortfolioDeletionOutboxStatus;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PortfolioDeletionOutboxRepository extends JpaRepository<PortfolioDeletionOutbox, Long> {

    List<PortfolioDeletionOutbox> findAllByFileUrlInAndStatus(List<String> fileUrls, PortfolioDeletionOutboxStatus status);
}
