package com.society.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.society.dto.GenerateMaintenanceResult;
import com.society.dto.MaintenanceConfigDTO;
import com.society.dto.MaintenanceResponseDTO;
import com.society.service.MaintenanceConfigService;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/admin/maintenance-config")
@RequiredArgsConstructor
@CrossOrigin
public class MaintenanceConfigController {

    private final MaintenanceConfigService service;

    @GetMapping
    public MaintenanceConfigDTO getConfig(HttpSession session) {
        return service.getMySocietyConfig(session);
    }

    @PostMapping
    public MaintenanceConfigDTO saveConfig(@RequestBody MaintenanceConfigDTO dto, HttpSession session) {
        return service.upsertConfig(dto, session);
    }
    
    // 3) Manual generate for selected month/year (safe for testing)
    @PostMapping("/generate")
    public ResponseEntity<String> generate(
            @RequestParam Integer billMonth,
            @RequestParam Integer billYear,
            HttpSession session) {

        GenerateMaintenanceResult result = service.generateForMySociety(billMonth, billYear, session);

        if (result.getOccupiedFlats() == 0) {
            return ResponseEntity.ok("No OCCUPIED flats in society. Nothing generated.");
        }

        if (result.getCreated() == 0 && result.getAlreadyExists() > 0) {
            return ResponseEntity.ok("Bills already generated for " + billMonth + "/" + billYear + ". Nothing new created.");
        }

        return ResponseEntity.ok(
                "Generated " + result.getCreated() + " bills for " + billMonth + "/" + billYear +
                " (Skipped " + result.getAlreadyExists() + " already existing)."
        );
    }

    // 4) View generated bills month/year (society wise)
    @GetMapping("/bills")
    public ResponseEntity<List<MaintenanceResponseDTO>> getBills(
            @RequestParam Integer billMonth,
            @RequestParam Integer billYear,
            HttpSession session) {

        return ResponseEntity.ok(service.getSocietyBills(billMonth, billYear, session));
    }
}
