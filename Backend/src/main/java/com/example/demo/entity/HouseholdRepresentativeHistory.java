package com.example.demo.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDateTime;

@Entity
@Table(name = "household_representative_history",
        indexes = @Index(name = "idx_rep_history_household_effective",
                columnList = "household_id,effective_from,effective_to"),
        uniqueConstraints = @UniqueConstraint(name = "uk_rep_history_request",
                columnNames = "head_change_request_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
public class HouseholdRepresentativeHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "household_id", nullable = false)
    @ToString.Exclude
    private Household household;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resident_id", nullable = false)
    @ToString.Exclude
    private Resident resident;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "head_change_request_id")
    @ToString.Exclude
    private HouseholdHeadChangeRequest headChangeRequest;

    @Column(name = "effective_from", nullable = false, columnDefinition = "DATETIME(6)")
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to", columnDefinition = "DATETIME(6)")
    private LocalDateTime effectiveTo;
}
