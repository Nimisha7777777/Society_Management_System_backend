package com.society.service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.List;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.society.dto.MaintenanceRequestDTO;
import com.society.dto.MaintenanceResponseDTO;
import com.society.entity.Flat;
import com.society.entity.Maintenance;
import com.society.entity.MaintenanceConfig;
import com.society.entity.User;
import com.society.entityenum.BhkType;
import com.society.entityenum.CalcMode;
import com.society.entityenum.FlatStatus;
import com.society.entityenum.PaymentStatus;
import com.society.entityenum.Role;
import com.society.repository.FlatRepository;
import com.society.repository.MaintenanceBhkRateRepository;
import com.society.repository.MaintenanceConfigRepository;
import com.society.repository.MaintenanceRepository;
import com.society.repository.UserRepository;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MaintenanceServiceImpl implements MaintenanceService {

    private final MaintenanceRepository maintenanceRepository;
    private final FlatRepository flatRepository;
    private final ModelMapper modelMapper;
    private final UserRepository userRepository;
	private final MaintenanceConfigRepository configRepo;
	private final MaintenanceBhkRateRepository bhkRateRepo;


    // ================= ADMIN =================
    @Override
    public MaintenanceResponseDTO createMaintenance(
            MaintenanceRequestDTO dto,
            HttpSession session) {

        User admin = getLoggedInUser(session);
        
        if (admin.getRole() != Role.ADMIN) throw new RuntimeException("FORBIDDEN");

        Flat flat = flatRepository
                .findBySociety_SocietyIdAndTowerNameAndFlatNumber(
                        admin.getSociety().getSocietyId(),
                        dto.getTowerName(),
                        dto.getFlatNumber()
                )
                .orElseThrow(() -> new RuntimeException("Flat not found"));

        Maintenance m = new Maintenance();
        m.setFlat(flat);
        m.setAmount(dto.getAmount());
        m.setDueDate(dto.getDueDate());
        m.setOverDueDate(dto.getOverDueDate());
        m.setPaymentStatus(PaymentStatus.PENDING);
        //needed after automation
        LocalDate due = dto.getDueDate();
        m.setBillMonth(due.getMonthValue());
        m.setBillYear(due.getYear());

        return mapToDTO(maintenanceRepository.save(m));
    }

    @Override
    public List<MaintenanceResponseDTO> getAllMaintenance(HttpSession session) {

        User admin = getLoggedInUser(session);
        
        if (admin.getRole() != Role.ADMIN) throw new RuntimeException("FORBIDDEN");
        
        Integer societyId = admin.getSociety().getSocietyId();

        return maintenanceRepository
                .findByFlat_Society_SocietyIdOrderByDueDateDesc(societyId)
                .stream()
                .map(this::mapToDTO)
                .toList();
    }

    @Override
    public MaintenanceResponseDTO approvePayment(Integer id, HttpSession session) {
    	
        User admin = getLoggedInUser(session);
        
        if (admin.getRole() != Role.ADMIN) throw new RuntimeException("FORBIDDEN");

        Integer societyId = admin.getSociety().getSocietyId();

        Maintenance m = maintenanceRepository
                .findByMaintenanceIdAndFlat_Society_SocietyId(id, societyId)
                .orElseThrow(() -> new RuntimeException("Maintenance not found"));
        
        if (m.getPaymentStatus() != PaymentStatus.APPROVAL_PENDING) {
            throw new RuntimeException("Only approval pending payments can be approved");
        }

        m.setPaymentStatus(PaymentStatus.PAID);
        m.setPaymentDate(LocalDate.now());

        return mapToDTO(maintenanceRepository.save(m));
    }

    @Override
    public MaintenanceResponseDTO rejectPayment(Integer id, HttpSession session) {
    	
        User admin = getLoggedInUser(session);
        
        if (admin.getRole() != Role.ADMIN) throw new RuntimeException("FORBIDDEN");

        Integer societyId = admin.getSociety().getSocietyId();

        Maintenance m = maintenanceRepository
                .findByMaintenanceIdAndFlat_Society_SocietyId(id, societyId)
                .orElseThrow(() -> new RuntimeException("Maintenance not found"));

        if (m.getPaymentStatus() != PaymentStatus.APPROVAL_PENDING) {
            throw new RuntimeException("Only approval-pending payments can be rejected");
        }

        m.setPaymentStatus(PaymentStatus.REJECTED);

        return mapToDTO(maintenanceRepository.save(m));
    }

    @Override
    public MaintenanceResponseDTO updateMaintenance(
            Integer id,
            MaintenanceRequestDTO dto,
            HttpSession session) {

        User admin = getLoggedInUser(session);
        
        if (admin.getRole() != Role.ADMIN) throw new RuntimeException("FORBIDDEN");
        
        Maintenance m = maintenanceRepository
        		   .findByMaintenanceIdAndFlat_Society_SocietyId(id, admin.getSociety().getSocietyId())
        		   .orElseThrow(() -> new RuntimeException("Maintenance not found"));
        
        if (m.getPaymentStatus() != PaymentStatus.PENDING) {
            throw new RuntimeException("Only pending maintenance can be edited");
        }

        Flat flat = flatRepository
                .findBySociety_SocietyIdAndTowerNameAndFlatNumber(
                        admin.getSociety().getSocietyId(),
                        dto.getTowerName(),
                        dto.getFlatNumber()
                )
                .orElseThrow(() -> new RuntimeException("Flat not found"));

        m.setFlat(flat);
        m.setAmount(dto.getAmount());
        m.setDueDate(dto.getDueDate());
        m.setOverDueDate(dto.getOverDueDate());
        //needed after automation
        LocalDate due = dto.getDueDate(); 
        m.setBillMonth(due.getMonthValue());
        m.setBillYear(due.getYear());

        return mapToDTO(maintenanceRepository.save(m));
    }

    @Override
    public void deleteMaintenance(Integer id, HttpSession session) {
    	
        User admin = getLoggedInUser(session);
        
        if (admin.getRole() != Role.ADMIN) throw new RuntimeException("FORBIDDEN");

        Maintenance m = maintenanceRepository
                .findByMaintenanceIdAndFlat_Society_SocietyId(
                        id,
                        admin.getSociety().getSocietyId()
                )
                .orElseThrow(() -> new RuntimeException("Maintenance not found"));

        if (m.getPaymentStatus() != PaymentStatus.PENDING) {
            throw new RuntimeException("Cannot delete paid or approval pending maintenance");
        }

        maintenanceRepository.delete(m);
    }

    // ================= RESIDENT =================
    @Override
    public List<MaintenanceResponseDTO> getMaintenanceByFlat(Integer flatId) {

        return maintenanceRepository.findByFlat_FlatId(flatId)
                .stream()
                .map(this::mapToDTO)
                .toList();
    }

    @Override
    public void uploadPaymentProof(
            Integer id,
            String transactionId,
            MultipartFile file) {

        Maintenance m = maintenanceRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Maintenance not found"));

        String fileName = System.currentTimeMillis() + "_" + file.getOriginalFilename();

        try {
            Path uploadPath = Paths.get("uploads");
            Files.createDirectories(uploadPath);
            Files.copy(file.getInputStream(), uploadPath.resolve(fileName));
        } catch (Exception e) {
            throw new RuntimeException("File upload failed");
        }

        m.setTransactionId(transactionId);
        m.setPaymentProof(fileName);
        m.setPaymentStatus(PaymentStatus.APPROVAL_PENDING);

        maintenanceRepository.save(m);
    }

    // ================= MAPPER =================
    private MaintenanceResponseDTO mapToDTO(Maintenance m) {

        MaintenanceResponseDTO dto =
                modelMapper.map(m, MaintenanceResponseDTO.class);

        dto.setFlatId(m.getFlat().getFlatId());
        dto.setTowerName(m.getFlat().getTowerName());
        dto.setFlatNumber(m.getFlat().getFlatNumber());

        return dto;
    }

    // ================= SESSION =================
    private User getLoggedInUser(HttpSession session) {
        Integer userId = (Integer) session.getAttribute("LOGGED_USER_ID");
        if (userId == null) throw new RuntimeException("UNAUTHORIZED");
        return userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }
    
    private MaintenanceConfig getConfigOrThrow(Integer societyId) {
        return configRepo.findBySociety_SocietyId(societyId)
                .orElseThrow(() -> new RuntimeException("Maintenance config not set for society"));
    }
    
    // Get latest pending maintenance for dashboard
    @Override
    public MaintenanceResponseDTO getPendingMaintenanceForFlat(Integer flatId) {
        return maintenanceRepository
                .findFirstByFlatIdAndPendingStatus(flatId, PaymentStatus.PENDING)
                .map(this::mapToDTO)
                .orElse(null);
    }
    
    // Core generation logic (can be called by scheduler)
    @Transactional
    @Override
    public void generateForSociety(Integer societyId, Integer billMonth, Integer billYear) {

        MaintenanceConfig config = getConfigOrThrow(societyId);

        List<Flat> occupiedFlats = flatRepository.findBySociety_SocietyIdAndStatus(
                societyId,
                FlatStatus.OCCUPIED
        );

        // due date = configured dueDay (cap to last day of month)
        LocalDate firstDay = LocalDate.of(billYear, billMonth, 1);
        int lastDay = firstDay.lengthOfMonth();
        int dueDay = Math.min(config.getDueDay(), lastDay);

        LocalDate dueDate = LocalDate.of(billYear, billMonth, dueDay);
        LocalDate overDueDate = dueDate.plusDays(config.getOverdueGraceDays());

        for (Flat flat : occupiedFlats) {

            boolean exists = maintenanceRepository.existsByFlat_FlatIdAndBillMonthAndBillYear(
                    flat.getFlatId(), billMonth, billYear
            );
            if (exists) continue; // already generated

            Maintenance m = new Maintenance();
            m.setFlat(flat);
            m.setBillMonth(billMonth);
            m.setBillYear(billYear);

            double amount;
            if (config.getCalcMode() == CalcMode.PER_SQFT) {
            	   amount = (flat.getAreaSqft() == null ? 0.0 : flat.getAreaSqft()) * config.getRatePerSqft();
            	} else {
            	   BhkType t = flat.getBhkType();
            	   amount = bhkRateRepo.findBySociety_SocietyIdAndBhkType(societyId, t)
            	            .orElseThrow(() -> new RuntimeException("BHK rate not set for " + t))
            	            .getAmount();
            }
            
            m.setAmount(amount);

            m.setDueDate(dueDate);
            m.setOverDueDate(overDueDate);
            m.setPaymentStatus(PaymentStatus.PENDING);

            maintenanceRepository.save(m);
        }
    }

}
