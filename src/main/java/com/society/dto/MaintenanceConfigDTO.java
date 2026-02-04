package com.society.dto;

import lombok.Data;

@Data
public class MaintenanceConfigDTO {
    private Double ratePerSqft;
    private Integer dueDay;
    private Integer overdueGraceDays;
    private Double overdueExtraAmount;
}
