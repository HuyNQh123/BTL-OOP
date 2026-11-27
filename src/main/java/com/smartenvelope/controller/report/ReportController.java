package com.smartenvelope.controller.report;

import com.smartenvelope.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import java.time.YearMonth;
import java.time.ZoneId;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.time.LocalDate;

/**
 * Controller xử lý báo cáo thống kê, biểu đồ thu chi và phân tích tài chính.
 * Phụ trách bởi: Thành viên 5.
 */
@Controller
@RequiredArgsConstructor
@RequestMapping("/reports")
public class ReportController {
    private final ReportService reportService;

    @GetMapping
    public String index(@RequestParam(required = false) Integer month, @RequestParam(required = false) Integer year,
                        @RequestParam(required = false) LocalDate startDate,
                        @RequestParam(required = false) LocalDate endDate, Model model) {
        YearMonth period;
        LocalDate reportStart;
        LocalDate reportEnd;
        String error = null;
        try {
            period = (month == null || year == null) ? YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh")) : YearMonth.of(year, month);
            reportStart = period.atDay(1);
            reportEnd = period.atEndOfMonth();
            if ((startDate == null) != (endDate == null)) error = "Hãy chọn cả ngày bắt đầu và ngày kết thúc.";
            else if (startDate != null && startDate.isAfter(endDate)) error = "Ngày bắt đầu không được sau ngày kết thúc.";
            else if (startDate != null) { reportStart = startDate; reportEnd = endDate; }
        } catch (RuntimeException ex) {
            period = YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh"));
            reportStart = period.atDay(1); reportEnd = period.atEndOfMonth();
            error = "Tháng/năm báo cáo không hợp lệ.";
        }
        model.addAttribute("month", period.getMonthValue());
        model.addAttribute("year", period.getYear());
        model.addAttribute("startDate", startDate);
        model.addAttribute("endDate", endDate);
        model.addAttribute("customRange", startDate != null && endDate != null && error == null);
        model.addAttribute("errorMessage", error);
        var summary = reportService.getSummary(reportStart, reportEnd);
        model.addAttribute("summary", summary);
        Map<String, Integer> categoryPercentages = new LinkedHashMap<>();
        summary.categoryBreakdowns().forEach((category, amount) -> {
            int percentage = summary.totalExpense().signum() == 0 ? 0
                    : amount.multiply(BigDecimal.valueOf(100))
                            .divide(summary.totalExpense(), 0, java.math.RoundingMode.DOWN).intValue();
            categoryPercentages.put(category, percentage);
        });
        model.addAttribute("categoryPercentages", categoryPercentages);
        model.addAttribute("rescueMap", startDate == null ? reportService.getBudgetRescueMap(period.getMonthValue(), period.getYear()) : Map.of());
        model.addAttribute("disciplineBadge", startDate == null ? reportService.getDisciplineBadge(period.getMonthValue(), period.getYear()) : "Báo cáo khoảng ngày tùy chọn");
        return "report/index";
    }
}

