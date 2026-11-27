package com.smartenvelope.repository;

import com.smartenvelope.entity.AccountReconciliation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AccountReconciliationRepository extends JpaRepository<AccountReconciliation, Long> {
    List<AccountReconciliation> findTop100ByWorkspaceIdOrderByCreatedAtDesc(Long workspaceId);
}
