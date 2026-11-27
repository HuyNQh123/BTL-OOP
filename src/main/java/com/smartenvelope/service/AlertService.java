package com.smartenvelope.service;

import com.smartenvelope.entity.*;
import com.smartenvelope.enums.*;
import com.smartenvelope.exception.ResourceNotFoundException;
import com.smartenvelope.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Service xử lý kiểm tra và phát sinh cảnh báo (cảnh báo khi phong bì đạt 80%,
 * vượt hạn mức, nhắc nhở định kỳ). Phụ trách bởi: Thành viên 4.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AlertService {

    private static final int DEFAULT_WARNING_THRESHOLD = 80;

    private final CurrentUserService currentUserService;
    private final WorkspaceContextService workspaceContext;
    private final BudgetPeriodRepository budgetRepository;
    private final EnvelopeRepository envelopeRepository;
    private final NotificationRepository notificationRepository;
    private final EmailService emailService;
    private final UserFinanceSettingsRepository settingsRepository;
    private final WorkspaceRepository workspaceRepository;

    @Transactional
    public List<Notification> getNotifications() {

        refreshBudgetAlerts();

        return notificationRepository
                .findByUserIdOrderByCreatedAtDesc(currentUserService.getCurrentUserId());
    }

    public long getUnreadNotificationCount() {
        Long userId = currentUserService.getCurrentUserId();
        return notificationRepository.countByUserIdAndStatus(userId, NotificationStatus.PENDING)
                + notificationRepository.countByUserIdAndStatus(userId, NotificationStatus.SENT);
    }

    @Transactional
    public void markAsRead(Long notificationId) {

        Long userId = currentUserService.getCurrentUserId();

        Notification notification = notificationRepository.findById(notificationId)
                .filter(item -> item.getUser().getId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông báo."));

        notification.setStatus(NotificationStatus.READ);
    }

    /** Tạo tối đa một cảnh báo cho mỗi phong bì, loại và ngày. */
    @Transactional
    public void refreshBudgetAlerts() {

        User user = currentUserService.getCurrentUser();

        Long workspaceId = workspaceContext.getCurrentWorkspaceId();

        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

        LocalDateTime startOfDay = today.atStartOfDay();

        List<Notification> existing = new ArrayList<>(
                notificationRepository.findByUserIdOrderByCreatedAtDesc(user.getId()));

        List<BudgetPeriod> budgets = budgetRepository
                .findByWorkspaceIdOrderByYearDescMonthDesc(workspaceId);
        int userThreshold = settingsRepository.findByUserId(user.getId())
                .map(UserFinanceSettings::getWarningThreshold).orElse(DEFAULT_WARNING_THRESHOLD);

        for (BudgetPeriod budget : budgets) {

            if (budget.getStatus() != BudgetStatus.CONFIRMED
                    || budget.getMonth() != today.getMonthValue()
                    || budget.getYear() != today.getYear()) {

                continue;
            }

            for (Envelope envelope : envelopeRepository.findByBudgetPeriodId(budget.getId())) {

                NotificationType type = getAlertType(envelope, userThreshold);

                if (type == null) {

                    continue;
                }

                String title = type == NotificationType.OVERSPENT ? "Đã chạm hạn mức"
                        : "Sắp chạm hạn mức";

                String message = String.format("Phong bì %s đã chi %s trên %s.", envelope.getName(),
                        envelope.getSpentAmount().toPlainString(),
                        envelope.getAllocatedAmount().toPlainString());

                String dedupeKey = "budget:" + user.getId() + ":" + workspaceId + ":" + envelope.getId()
                        + ":" + type.name() + ":" + today;
                boolean alreadyCreated = notificationRepository.existsByDedupeKey(dedupeKey)
                        || existing.stream().anyMatch(item -> item.getType() == type && item.getTitle().equals(title)
                                && item.getCreatedAt() != null && !item.getCreatedAt().isBefore(startOfDay)
                                && item.getMessage().contains("Phong bì " + envelope.getName() + " "));

                if (!alreadyCreated) {

                    Notification notification = new Notification(user, type, title, message,
                            "/budgets");
                    notification.setDedupeKey(dedupeKey);

                    notification.setStatus(NotificationStatus.SENT);

                    Notification saved = notificationRepository.save(notification);
                    emailService.sendNotificationEmail(saved);
                }
            }
        }
    }

    /**
     * Chạy mỗi phút một lần; các thiết lập kiểm soát thời điểm nhắc nhở, đồng
     * thời các thông báo nhắc nhở được loại bỏ trùng lặp theo giờ/ngày.
     */
    @Transactional
    public void runScheduledReminders() {

        // Lấy thời gian và duyệt người dùng
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).withSecond(0)
                .withNano(0);
        LocalDate today = now.toLocalDate();

        // Lấy mọi bản ghi cài đặt đã lưu
        for (UserFinanceSettings settings : settingsRepository.findAll()) {

            User user = settings.getUser();

            LocalTime budgetReminder = settings.getBudgetReminderTime() == null
                    ? LocalTime.of(10, 0)
                    : settings.getBudgetReminderTime();
            LocalTime stopSpendingReminder = settings.getDailyReminderTime() == null
                    ? LocalTime.of(22, 0)
                    : settings.getDailyReminderTime();

            // Nhánh nhắc phân bổ ngân sách
            if (isHourlyReminderTime(now.toLocalTime(), budgetReminder, stopSpendingReminder)
                    && !hasConfirmedBudget(user, today)) {

                LocalDateTime hourStart = now.withMinute(0);

                createReminderUnlessExists(user, NotificationType.BUDGET_REMINDER,
                        "Cần phân bổ ngân sách",
                        "Ngân sách tháng này chưa được phân bổ và xác nhận. Hãy hoàn tất kế hoạch chi tiêu.",
                        "/budgets", hourStart, hourStart.plusHours(1));
            }

            // Nhắc kết thúc chi tiêu
            if (now.toLocalTime().getHour() == stopSpendingReminder.getHour()
                    && now.toLocalTime().getMinute() == stopSpendingReminder.getMinute()) {

                LocalDateTime dayStart = today.atStartOfDay();

                createReminderUnlessExists(user, NotificationType.DAILY_CLOSE,
                        "Đến giờ kết thúc chi tiêu",
                        "Hãy dừng các khoản chi trong ngày và rà soát lại giao dịch đã phát sinh.",
                        "/transactions", dayStart, dayStart.plusDays(1));
            }
        }
    }

    private boolean isHourlyReminderTime(LocalTime now, LocalTime reminder, LocalTime stop) {

        if (now.isBefore(reminder) || !now.isBefore(stop)
                || now.getMinute() != reminder.getMinute())
            return false;

        return (now.toSecondOfDay() - reminder.toSecondOfDay()) % 3600 == 0;
    }

    // User này có ít nhất một ngân sách cá nhân của tháng/năm được truyền vào
    // đã ở trạng thái CONFIRMED hoặc CLOSED không?
    private boolean hasConfirmedBudget(User user, LocalDate today) {

        // Lấy các workspace cá nhân do user sở hữu
        return workspaceRepository.findByOwnerIdAndType(user.getId(), WorkspaceType.PERSONAL)
                .stream()
                .map(workspace -> budgetRepository.findByWorkspaceIdAndMonthAndYear(
                        workspace.getId(), today.getMonthValue(), today.getYear()).orElse(null))
                .anyMatch(budget -> budget != null && (budget.getStatus() == BudgetStatus.CONFIRMED
                        || budget.getStatus() == BudgetStatus.CLOSED));
    }

    // Chỉ tạo thông báo khi chưa có thông báo cùng loại cho cùng user trong
    // khoảng thời gian đã định.
    private void createReminderUnlessExists(User user, NotificationType type, String title,
            String message, String actionUrl, LocalDateTime start, LocalDateTime end) {

        // Hỏi xem có bản ghi nào trùng chưa. Nếu chưa thì tiếp tục
        if (!notificationRepository.existsByUserIdAndTypeAndCreatedAtBetween(user.getId(), type,
                start, end)) {

            // Nếu chưa có, code tạo Notification
            Notification notification = new Notification(user, type, title, message, actionUrl);
            notification.setStatus(NotificationStatus.SENT);
            Notification saved = notificationRepository.save(notification);

            emailService.sendNotificationEmail(saved);
        }
    }

    private NotificationType getAlertType(Envelope envelope, int threshold) {

        BigDecimal allocated = envelope.getAllocatedAmount();

        BigDecimal spent = envelope.getSpentAmount();

        if (allocated == null || spent == null || spent.signum() <= 0) {

            return null;
        }
        if (allocated.signum() <= 0 || spent.compareTo(allocated) >= 0) {

            return NotificationType.OVERSPENT;
        }

        BigDecimal percentUsed = spent.multiply(BigDecimal.valueOf(100)).divide(allocated, 2,
                java.math.RoundingMode.DOWN);

        return percentUsed.compareTo(BigDecimal.valueOf(threshold)) >= 0
                ? NotificationType.NEAR_LIMIT
                : null;
    }
}
