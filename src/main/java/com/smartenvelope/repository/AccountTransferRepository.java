package com.smartenvelope.repository;

import com.smartenvelope.entity.AccountTransfer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountTransferRepository extends JpaRepository<AccountTransfer, Long> {
    java.util.List<AccountTransfer> findTop100ByWorkspaceIdOrderByCreatedAtDesc(Long workspaceId);
}
