package com.society.scheduler;

import com.society.repository.SocietyRepository;
import com.society.service.MaintenanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
@RequiredArgsConstructor
public class MaintenanceScheduler {

    private final SocietyRepository societyRepository;
    private final MaintenanceService maintenanceService;

    // Runs at 1 AM on the 1st day of every month
    @Scheduled(cron = "0 0 1 1 * ?")
    //for testing
    //@Scheduled(cron = "0 * * * * ?")
    public void runMonthly() {

        LocalDate now = LocalDate.now();
        int billMonth = now.getMonthValue();
        int billYear = now.getYear();

        societyRepository.findAll().forEach(society -> {
            maintenanceService.generateForSociety(
                    society.getSocietyId(),
                    billMonth,
                    billYear
            );
        });
    }
}
