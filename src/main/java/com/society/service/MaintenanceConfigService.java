package com.society.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.society.dto.GenerateMaintenanceResult;
import com.society.dto.MaintenanceConfigDTO;
import com.society.dto.MaintenanceResponseDTO;
import com.society.entity.Flat;
import com.society.entity.Maintenance;
import com.society.entity.MaintenanceBhkRate;
import com.society.entity.MaintenanceConfig;
import com.society.entity.User;
import com.society.entityenum.BhkType;
import com.society.entityenum.CalcMode;
import com.society.entityenum.FlatStatus;
import com.society.entityenum.PaymentStatus;
import com.society.repository.FlatRepository;
import com.society.repository.MaintenanceBhkRateRepository;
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
    private final MaintenanceBhkRateRepository bhkRateRepo;

    // Helper Method
    private User getLoggedInUser(HttpSession session) {
        Integer userId = (Integer) session.getAttribute("LOGGED_USER_ID");
        if (userId == null) throw new RuntimeException("UNAUTHORIZED");
        return userRepo.findById(userId).orElseThrow(() -> new RuntimeException("User not found"));
    }
    
    private boolean isPositive(Double v) {
        return v != null && v > 0;
    }

    private void saveOrDeleteBhkRate(User user, BhkType type, Double amount) {
        Integer societyId = user.getSociety().getSocietyId();

        if (amount == null || amount <= 0) {
            // delete rate if exists (means admin removed this type)
            bhkRateRepo.findBySociety_SocietyIdAndBhkType(societyId, type)
                    .ifPresent(bhkRateRepo::delete);
            return;
        }

        MaintenanceBhkRate rate = bhkRateRepo.findBySociety_SocietyIdAndBhkType(societyId, type)
                .orElseGet(() -> {
                    MaintenanceBhkRate r = new MaintenanceBhkRate();
                    r.setSociety(user.getSociety());
                    r.setBhkType(type);
                    return r;
                });

        rate.setAmount(amount);
        bhkRateRepo.save(rate);
    }


    private Double getBhkAmountOrNull(Integer societyId, BhkType type) {
        return bhkRateRepo.findBySociety_SocietyIdAndBhkType(societyId, type)
                .map(MaintenanceBhkRate::getAmount)
                .orElse(null);
    }


    @Transactional
    public MaintenanceConfigDTO upsertConfig(MaintenanceConfigDTO dto, HttpSession session) {
    	
        User user = getLoggedInUser(session);
        if (!user.getRole().name().equals("ADMIN")) 
        	throw new RuntimeException("Only admin can set config");

        Integer societyId = user.getSociety().getSocietyId();

        MaintenanceConfig config = configRepo.findBySociety_SocietyId(societyId)
                .orElseGet(() -> {
                    MaintenanceConfig c = new MaintenanceConfig();
                    c.setSociety(user.getSociety());
                    return c;
                });

        // 1) calcMode required
        if (dto.getCalcMode() == null || dto.getCalcMode().isBlank()) {
            throw new RuntimeException("calcMode is required (PER_SQFT or FIXED_BY_BHK)");
        }
        
        CalcMode mode;
        try {
            mode = CalcMode.valueOf(dto.getCalcMode());
        } catch (Exception e) {
            throw new RuntimeException("Invalid calcMode. Use PER_SQFT or FIXED_BY_BHK");
        }

        config.setCalcMode(mode);
        
        // 2) apply common values
        if (dto.getDueDay() != null) config.setDueDay(dto.getDueDay());
        if (dto.getOverdueGraceDays() != null) config.setOverdueGraceDays(dto.getOverdueGraceDays());
        if (dto.getOverdueExtraAmount() != null) config.setOverdueExtraAmount(dto.getOverdueExtraAmount());
        
        // 3) common validation
        if (config.getDueDay() < 1 || config.getDueDay() > 31)
            throw new RuntimeException("dueDay must be 1-31");

        if (config.getOverdueGraceDays() < 0 || config.getOverdueGraceDays() > 60)
            throw new RuntimeException("overdueGraceDays too high");

        if (config.getOverdueExtraAmount() < 0)
            throw new RuntimeException("overdueExtraAmount must be >= 0");
        
        
        // 4) mode-specific save + validation
        if (mode == CalcMode.PER_SQFT) {

            if (dto.getRatePerSqft() == null || dto.getRatePerSqft() <= 0)
                throw new RuntimeException("ratePerSqft must be > 0");

            config.setRatePerSqft(dto.getRatePerSqft());

        } else { // FIXED_BY_BHK

            config.setRatePerSqft(0.0);

         // FIXED_BY_BHK
            config.setRatePerSqft(0.0);

            // at least one BHK amount must be provided
            boolean anyProvided =
                    isPositive(dto.getBhk1Amount()) ||
                    isPositive(dto.getBhk2Amount()) ||
                    isPositive(dto.getBhk3Amount()) ||
                    isPositive(dto.getBhk4Amount());

            if (!anyProvided) {
                throw new RuntimeException("Provide at least one BHK amount (1BHK/2BHK/3BHK/4BHK)");
            }

            // upsert only those provided; delete those not provided / zero
            saveOrDeleteBhkRate(user, BhkType.BHK_1, dto.getBhk1Amount());
            saveOrDeleteBhkRate(user, BhkType.BHK_2, dto.getBhk2Amount());
            saveOrDeleteBhkRate(user, BhkType.BHK_3, dto.getBhk3Amount());
            saveOrDeleteBhkRate(user, BhkType.BHK_4, dto.getBhk4Amount());

        }

        MaintenanceConfig saved = configRepo.save(config);

        MaintenanceConfigDTO res = new MaintenanceConfigDTO();
        res.setCalcMode(saved.getCalcMode().name());
        res.setRatePerSqft(saved.getRatePerSqft());
        res.setDueDay(saved.getDueDay());
        res.setOverdueGraceDays(saved.getOverdueGraceDays());
        res.setOverdueExtraAmount(saved.getOverdueExtraAmount());

        // If FIXED_BY_BHK, return stored rates
        if (saved.getCalcMode() == CalcMode.FIXED_BY_BHK) {
            res.setBhk1Amount(getBhkAmountOrNull(societyId, BhkType.BHK_1));
            res.setBhk2Amount(getBhkAmountOrNull(societyId, BhkType.BHK_2));
            res.setBhk3Amount(getBhkAmountOrNull(societyId, BhkType.BHK_3));
            res.setBhk4Amount(getBhkAmountOrNull(societyId, BhkType.BHK_4));
        }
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
                    c.setCalcMode(CalcMode.PER_SQFT);
                    c.setRatePerSqft(0.0);
                    c.setDueDay(28);
                    c.setOverdueGraceDays(5);
                    c.setOverdueExtraAmount(0.0);
                    return c;
                });

        MaintenanceConfigDTO dto = new MaintenanceConfigDTO();
        dto.setCalcMode(config.getCalcMode().name());
        dto.setRatePerSqft(config.getRatePerSqft());
        dto.setDueDay(config.getDueDay());
        dto.setOverdueGraceDays(config.getOverdueGraceDays());
        dto.setOverdueExtraAmount(config.getOverdueExtraAmount());
        
        if (config.getCalcMode() == CalcMode.FIXED_BY_BHK) {
            dto.setBhk1Amount(getBhkAmountOrNull(societyId, BhkType.BHK_1));
            dto.setBhk2Amount(getBhkAmountOrNull(societyId, BhkType.BHK_2));
            dto.setBhk3Amount(getBhkAmountOrNull(societyId, BhkType.BHK_3));
            dto.setBhk4Amount(getBhkAmountOrNull(societyId, BhkType.BHK_4));
        }
        
        return dto;
    }
    
    @Transactional
    public GenerateMaintenanceResult generateForMySociety(Integer billMonth, Integer billYear, HttpSession session) {
        User user = getLoggedInUser(session);
        if (!user.getRole().name().equals("ADMIN")) throw new RuntimeException("Only admin");
        Integer societyId = user.getSociety().getSocietyId();
        return generateForSociety(societyId, billMonth, billYear);
    }

    @Transactional
    public GenerateMaintenanceResult generateForSociety(Integer societyId, Integer billMonth, Integer billYear) {

        MaintenanceConfig config = configRepo.findBySociety_SocietyId(societyId)
                .orElseThrow(() -> new RuntimeException("Maintenance config not set"));

        List<Flat> occupiedFlats = flatRepo.findBySociety_SocietyIdAndStatus(
                societyId, FlatStatus.OCCUPIED
        );

        int occupiedCount = occupiedFlats.size();
        int created = 0;
        int alreadyExists = 0;

        // due date = configured dueDay (cap to last day of month)
        LocalDate firstDay = LocalDate.of(billYear, billMonth, 1);
        int lastDay = firstDay.lengthOfMonth();
        int dueDay = Math.min(config.getDueDay(), lastDay);

        LocalDate dueDate = LocalDate.of(billYear, billMonth, dueDay);
        LocalDate overDueDate = dueDate.plusDays(config.getOverdueGraceDays());

        for (Flat flat : occupiedFlats) {

            boolean exists = maintenanceRepo.existsByFlat_FlatIdAndBillMonthAndBillYear(
                    flat.getFlatId(), billMonth, billYear
            );

            if (exists) {
                alreadyExists++;
                continue;
            }

            double amount;

            if (config.getCalcMode() == CalcMode.PER_SQFT) {
                double area = flat.getAreaSqft() == null ? 0.0 : flat.getAreaSqft();
                amount = area * config.getRatePerSqft();
            } else {
                BhkType type = flat.getBhkType();
                amount = bhkRateRepo.findBySociety_SocietyIdAndBhkType(societyId, type)
                        .orElseThrow(() -> new RuntimeException("BHK rate not set for " + type))
                        .getAmount();
            }

            Maintenance m = new Maintenance();
            m.setFlat(flat);
            m.setBillMonth(billMonth);
            m.setBillYear(billYear);
            m.setAmount(amount);
            m.setDueDate(dueDate);
            m.setOverDueDate(overDueDate);
            m.setPaymentStatus(PaymentStatus.PENDING);

            maintenanceRepo.save(m);
            created++;
        }

        return new GenerateMaintenanceResult(occupiedCount, created, alreadyExists);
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

