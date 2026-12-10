package com.example.demo.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "fee_types", uniqueConstraints = {
        @UniqueConstraint(name = "uq_fee_type_code", columnNames = {"fee_code"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FeeType {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "fee_code", nullable = false, length = 32)
    private String feeCode;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "unit", nullable = false, length = 40)
    private String unit;

    @Column(name = "default_amount")
    private Long defaultAmount;

    @Column(name = "mandatory", nullable = false)
    private boolean mandatory;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "description", length = 255)
    private String description;
}
