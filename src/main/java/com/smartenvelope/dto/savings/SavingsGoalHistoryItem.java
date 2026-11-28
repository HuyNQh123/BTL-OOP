package com.smartenvelope.dto.savings;

import com.smartenvelope.entity.PiggyBankEntry;
import com.smartenvelope.enums.PiggyBankEntryType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SavingsGoalHistoryItem(
        LocalDateTime createdAt,
        String action,
        BigDecimal amount,
        String envelope,
        String note,
        boolean withdrawal) {

    public SavingsGoalHistoryItem(PiggyBankEntry entry) {
        this(entry.getCreatedAt(), actionFor(entry.getType()), entry.getAmount(), envelopeFor(entry),
                entry.getNote(), entry.getType() == PiggyBankEntryType.WITHDRAW);
    }

    private static String actionFor(PiggyBankEntryType type) {
        return switch (type) {
            case MANUAL_DEPOSIT -> "Nạp tiền";
            case SWEEP -> "Nhận tiền dư";
            case WITHDRAW -> "Rút tiền";
        };
    }

    private static String envelopeFor(PiggyBankEntry entry) {
        if (entry.getType() == PiggyBankEntryType.WITHDRAW) {
            return entry.getDestinationEnvelope() == null
                    ? "Lần rút trước đây không ghi phong bì nhận"
                    : "Phong bì nhận: " + entry.getDestinationEnvelope().getName();
        }
        return entry.getSourceEnvelope() == null
                ? "Không có phong bì nguồn"
                : "Phong bì nguồn: " + entry.getSourceEnvelope().getName();
    }
}
