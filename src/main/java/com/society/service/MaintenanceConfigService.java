package com.society.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.society.dto.MaintenanceConfigDTO;
import com.society.dto.MaintenanceResponseDTO;
import com.society.entity.Flat;
import com.society.entity.Maintenance;
import com.society.entity.MaintenanceConfig;
import com.society.entity.User;
import com.society.entityenum.FlatStatus;
import com.society.entityenum.PaymentStatus;
import com.society.repository.FlatRepository;
import com.society.repository.MaintenanceConfigRepository;
import com.society.repository.MaintenanceRepository;
import com.society.repository.UserRepository;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MaintenanceConfigService {

    private final MaintenanceConfigRepository configRepo;
    private final UserRepository userRepo;
    private final FlatRepository flatRepo;
    private final MaintenanceRepository maintenanceRepo;


    private User getLoggedInUser(HttpSession session) {
        Integer userId = (Integer) session.getAttribute("LOGGED_USER_ID");
        if (userId == null) throw new RuntimeException("UNAUTHORIZED");
        return userRepo.findById(userId).orElseThrow(() -> new RuntimeException("User not found"));
    }

    @Transactional
    public MaintenanceConfigDTO upsertConfig(MaintenanceConfigDTO dto, HttpSession session) {
        User user = getLoggedInUser(session);
        if (!user.getRole().name().equals("ADMIN")) throw new RuntimeException("Only admin can set config");

        Integer societyId = user.getSociety().getSocietyId();

        MaintenanceConfig config = configRepo.findBySociety_SocietyId(societyId)
                .orElseGet(() -> {
                    MaintenanceConfig c = new MaintenanceConfig();
                    c.setSociety(user.getSociety());
                    return c;
                });

        // apply values (use defaults if null)
        if (dto.getRatePerSqft() != null) config.setRatePerSqft(dto.getRatePerSqft());
        if (dto.getDueDay() != null) config.setDueDay(dto.getDueDay());
        if (dto.getOverdueGraceDays() != null) config.setOverdueGraceDays(dto.getOverdueGraceDays());
        if (dto.getOverdueExtraAmount() != null) config.setOverdueExtraAmount(dto.getOverdueExtraAmount());

        // small validation
        if (config.getDueDay() < 1 || config.getDueDay() > 31) throw new RuntimeException("dueDay must be 1-31");
        if (config.getOverdueGraceDays() < 0 || config.getOverdueGraceDays() > 60) throw new RuntimeException("overdueGraceDays too high");
        if (config.getRatePerSqft() <= 0) throw new RuntimeException("ratePerSqft must be > 0");
        if (config.getOverdueExtraAmount() < 0) throw new RuntimeException("overdueExtraAmount must be >= 0");

        MaintenanceConfig saved = configRepo.save(config);

        MaintenanceConfigDTO res = new MaintenanceConfigDTO();
        res.setRatePerSqft(saved.getRatePerSqft());
        res.setDueDay(saved.getDueDay());
        res.setOverdueGraceDays(saved.getOverdueGraceDays());
        res.setOverdueExtraAmount(saved.getOverdueExtraAmount());
        return res;
    }

    @Transactional(readOnly = true)
    public MaintenanceConfigDTO getMySocietyConfig(HttpSession session) {
        User user = getLoggedInUser(session);
        Integer societyId = user.getSociety().getSocietyId();

        MaintenanceConfig config = configRepo.findBySociety_SocietyId(societyId)
                .orElseGet(() -> {
                    // If not set, return defaults (don’t auto insert here; admin can save later)
                    MaintenanceConfig c = new MaintenanceConfig();
                    c.setRatePerSqft(3.0);
                    c.setDueDay(28);
                    c.setOverdueGraceDays(5);
                    c.setOverdueExtraAmount(0.0);
                    return c;
                });

        MaintenanceConfigDTO dto = new MaintenanceConfigDTO();
        dto.setRatePerSqft(config.getRatePerSqft());
        dto.setDueDay(config.getDueDay());
        dto.setOverdueGraceDays(config.getOverdueGraceDays());
        dto.setOverdueExtraAmount(config.getOverdueExtraAmount());
        return dto;
    }
    
    @Transactional
    public void generateForMySociety(Integer billMonth, Integer billYear, HttpSession session) {
        User user = getLoggedInUser(session);
        if (!user.getRole().name().equals("ADMIN")) throw new RuntimeException("Only admin");

        Integer societyId = user.getSociety().getSocietyId();
        generateForSociety(societyId, billMonth, billYear);
    }

    @Transactional
    public void generateForSociety(Integer societyId, Integer billMonth, Integer billYear) {

        MaintenanceConfig config = configRepo.findBySociety_SocietyId(societyId)
                .orElseThrow(() -> new RuntimeException("Maintenance config not set"));

        List<Flat> occupiedFlats = flatRepo.findBySociety_SocietyIdAndStatus(
                societyId, FlatStatus.OCCUPIED
        );

        LocalDate firstDay = LocalDate.of(billYear, billMonth, 1);
        int lastDay = firstDay.lengthOfMonth();
        int dueDay = Math.min(config.getDueDay(), lastDay);

        LocalDate dueDate = LocalDate.of(billYear, billMonth, dueDay);
        LocalDate overDueDate = dueDate.plusDays(config.getOverdueGraceDays());

        for (Flat flat : occupiedFlats) {

            boolean exists = maintenanceRepo.existsByFlat_FlatIdAndBillMonthAndBillYear(
                    flat.getFlatId(), billMonth, billYear
            );
            if (exists) continue;

            double area = flat.getAreaSqft() == null ? 0.0 : flat.getAreaSqft();
            double amount = area * config.getRatePerSqft();

            Maintenance m = new Maintenance();
            m.setFlat(flat);
            m.setBillMonth(billMonth);
            m.setBillYear(billYear);
            m.setAmount(amount);
            m.setDueDate(dueDate);
            m.setOverDueDate(overDueDate);
            m.setPaymentStatus(PaymentStatus.PENDING);

            maintenanceRepo.save(m);
        }
    }
    
    private MaintenanceResponseDTO mapToDto(Maintenance m) {
        MaintenanceResponseDTO dto = new MaintenanceResponseDTO();
        dto.setMaintenanceId(m.getMaintenanceId());
        dto.setTowerName(m.getFlat().getTowerName());
        dto.setFlatNumber(m.getFlat().getFlatNumber());
        dto.setAmount(m.getAmount());
        dto.setDueDate(m.getDueDate());
        dto.setOverDueDate(m.getOverDueDate());
        dto.setPaymentStatus(m.getPaymentStatus());
        dto.setTransactionId(m.getTransactionId());
        dto.setPaymentProof(m.getPaymentProof());
        dto.setBillMonth(m.getBillMonth());
        dto.setBillYear(m.getBillYear());
        return dto;
    }

    

    @Transactional(readOnly = true)
    public List<MaintenanceResponseDTO> getSocietyBills(Integer billMonth, Integer billYear, HttpSession session) {
        User user = getLoggedInUser(session);
        if (!user.getRole().name().equals("ADMIN")) throw new RuntimeException("Only admin");

        Integer societyId = user.getSociety().getSocietyId();

        // ⚠️ Use YOUR EXISTING mapper method in MaintenanceService if you already have it.
        // Here assuming repository already returns MaintenanceResponseDTO, else map manually.
        return maintenanceRepo
                .findByFlat_Society_SocietyIdAndBillMonthAndBillYearOrderByDueDateDesc(societyId, billMonth, billYear)
                .stream()
                .map(this::mapToDto)   // use your own mapper
                .toList();
    } 
}

