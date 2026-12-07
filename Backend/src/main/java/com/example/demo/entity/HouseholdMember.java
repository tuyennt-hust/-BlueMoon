package com.example.demo.entity;

import com.example.demo.enums.HouseholdRole;
import com.example.demo.enums.PresenceStatus;
import com.example.demo.enums.ResidenceType;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDate;

@Entity
@Table(name = "household_members",
        uniqueConstraints = @UniqueConstraint(name = "uk_household_member_previous",
                columnNames = "previous_membership_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
public class HouseholdMember {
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "previous_membership_id")
    @ToString.Exclude
    private HouseholdMember previousMembership;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "residence_type", nullable = false)
    private ResidenceType residenceType;

    @Enumerated(EnumType.STRING)
    @Column(name = "presence_status", nullable = false)
    private PresenceStatus presenceStatus = PresenceStatus.PRESENT;

    @Enumerated(EnumType.STRING)
    @Column(name = "household_role", nullable = false)
    private HouseholdRole householdRole = HouseholdRole.MEMBER;
}
