package com.society.entity;

import lombok.Data;
import lombok.NoArgsConstructor;

import com.society.entityenum.CalcMode;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;


@Entity
@Table(name = "maintenance_config")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MaintenanceConfig extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "config_id")
    private Integer configId;

    @OneToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "society_id", nullable = false, unique = true)
    private Society society;

    @Column(name = "due_day", nullable = false)
    private Integer dueDay = 28;

    @Column(name = "overdue_grace_days", nullable = false)
    private Integer overdueGraceDays = 5;

    @Column(name = "overdue_extra_amount", nullable = false)
    private Double overdueExtraAmount = 0.0;
    
    @Enumerated(EnumType.STRING)
    @Column(name="calc_mode", nullable=false)
    private CalcMode calcMode = CalcMode.PER_SQFT;

    @Column(name = "rate_per_sqft", nullable = false)
    private Double ratePerSqft = 0.0;
}
