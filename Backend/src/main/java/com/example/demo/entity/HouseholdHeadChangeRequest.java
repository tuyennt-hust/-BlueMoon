package com.example.demo.entity;

import com.example.demo.enums.HeadChangeRequestStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDate;

@Entity
@Table(name = "household_head_change_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
public class HouseholdHeadChangeRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "household_id", nullable = false)
    @ToString.Exclude
    private Household household;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requested_by_resident_id", nullable = false)
    @ToString.Exclude
    private Resident requestedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private HeadChangeRequestStatus status = HeadChangeRequestStatus.PENDING;

    @Column(name = "requested_date", nullable = false)
    private LocalDate requestedDate;

    @Column(name = "reviewed_date")
    private LocalDate reviewedDate;

    @Column(name = "reviewed_by_username")
    private String reviewedByUsername;
}
