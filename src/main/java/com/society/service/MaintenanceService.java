package com.society.service;

import java.util.List;

import org.springframework.web.multipart.MultipartFile;

import com.society.dto.MaintenanceRequestDTO;
import com.society.dto.MaintenanceResponseDTO;

import jakarta.servlet.http.HttpSession;

public interface MaintenanceService {

    MaintenanceResponseDTO createMaintenance(
            MaintenanceRequestDTO dto,
            HttpSession session
    );

    List<MaintenanceResponseDTO> getAllMaintenance(HttpSession session);

    List<MaintenanceResponseDTO> getMaintenanceByFlat(Integer flatId);

    MaintenanceResponseDTO approvePayment(Integer id, HttpSession session);

    MaintenanceResponseDTO rejectPayment(Integer id, HttpSession session);

    MaintenanceResponseDTO updateMaintenance(
            Integer id,
            MaintenanceRequestDTO dto,
            HttpSession session
    );

    void deleteMaintenance(Integer id, HttpSession session);

    void uploadPaymentProof(
            Integer id,
            String transactionId,
            MultipartFile file
    );
    
    public MaintenanceResponseDTO getPendingMaintenanceForFlat(Integer flatId);

	void generateForSociety(Integer societyId, Integer billMonth, Integer billYear);



}
