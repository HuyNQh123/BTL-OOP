package com.smartenvelope.dto.account;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record AccountTransferRequest(@NotNull Long fromAccountId, @NotNull Long toAccountId,
        @NotNull @DecimalMin("1") BigDecimal amount, @Size(max = 255) String note) { }
