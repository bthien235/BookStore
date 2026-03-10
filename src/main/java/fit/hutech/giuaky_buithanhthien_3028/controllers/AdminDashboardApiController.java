package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.services.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ADMIN')")
public class AdminDashboardApiController {
    private final DashboardService dashboardService;

    @GetMapping
    public DashboardService.DashboardVm getDashboardMetrics(@RequestParam(required = false) LocalDate fromDate,
                                                            @RequestParam(required = false) LocalDate toDate) {
        return dashboardService.getDashboardMetrics(fromDate, toDate);
    }
}
