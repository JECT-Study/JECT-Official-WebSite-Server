package org.ject.support.admin.mail.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * 메일 시나리오 조회 담당 리포지토리
 */
@Repository
public interface MailScenarioRepository extends JpaRepository<MailScenario, Long>, MailScenarioQueryRepository {
}
