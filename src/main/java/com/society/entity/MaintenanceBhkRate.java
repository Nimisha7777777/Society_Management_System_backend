package com.society.entity;

import com.society.entityenum.BhkType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Data;

@Entity
@Table(name="maintenance_bhk_rate")
@Data
public class MaintenanceBhkRate extends BaseEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  @ManyToOne
  @JoinColumn(name="society_id", nullable=false)
  private Society society;

  @Enumerated(EnumType.STRING)
  @Column(name="bhk_type", nullable=false)
  private BhkType bhkType;

  @Column(nullable=false)
  private Double amount;
}
