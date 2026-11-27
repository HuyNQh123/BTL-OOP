package com.smartenvelope.service;

import com.smartenvelope.dto.settings.FinanceSettingsRequest;
import com.smartenvelope.entity.UserFinanceSettings;
import com.smartenvelope.repository.UserFinanceSettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FinanceSettingsService {

    private final UserFinanceSettingsRepository settingsRepository;
    private final CurrentUserService currentUserService;

    // Lấy dữ liệu để hiện form
    public UserFinanceSettings getCurrentSettings() {

        // Service lấy ID của user hiện tại
        Long userId = currentUserService.getCurrentUserId();

        return settingsRepository.findByUserId(userId).orElseGet(() -> {

            UserFinanceSettings settings = new UserFinanceSettings(
                    currentUserService.getCurrentUser(), "50/30/20", 5, 80);

            return settings;
        });
    }

    // Kiểm tra đã lưu thật chưa
    public boolean hasCurrentSettings() {
        return settingsRepository.existsByUserId(currentUserService.getCurrentUserId());
    }

    // Lưu form
    @Transactional
    public void updateCurrentSettings(FinanceSettingsRequest request) {

        // Tìm bản ghi cài đặt của user hiện tại.
        // Nếu chưa có, tạo bản ghi mới với các giá trị ban đầu.
        UserFinanceSettings settings = settingsRepository
                .findByUserId(currentUserService.getCurrentUserId())
                .orElseGet(() -> new UserFinanceSettings(currentUserService.getCurrentUser(),
                        "50/30/20", 5, 80));

        settings.setSalaryDay(request.salaryDay());
        settings.setDefaultRule(request.defaultRule());
        settings.setExpectedSalary(request.expectedSalary());
        settings.setHourlyWage(request.hourlyWage());
        settings.setWarningThreshold(request.warningThreshold());
        settings.setBudgetReminderTime(request.budgetReminderTime());
        settings.setDailyReminderTime(request.dailyReminderTime());
        settingsRepository.save(settings);
    }
}
