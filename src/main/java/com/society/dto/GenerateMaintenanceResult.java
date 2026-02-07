package com.society.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class GenerateMaintenanceResult {
    private int occupiedFlats;
    private int created;
    private int alreadyExists;
}