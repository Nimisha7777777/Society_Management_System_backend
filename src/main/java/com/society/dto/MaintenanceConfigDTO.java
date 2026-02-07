package com.society.dto;

import lombok.Data;

@Data
public class MaintenanceConfigDTO {
    private String calcMode; // "PER_SQFT" or "FIXED_BY_BHK"
	
    private Double ratePerSqft;
    private Integer dueDay;
    private Integer overdueGraceDays;
    private Double overdueExtraAmount;
    
    // for FIXED_BY_BHK
    private Double bhk1Amount;
    private Double bhk2Amount;
    private Double bhk3Amount;
    private Double bhk4Amount;
}
