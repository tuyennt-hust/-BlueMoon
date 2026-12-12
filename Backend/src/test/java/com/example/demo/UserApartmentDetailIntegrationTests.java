package com.example.demo;

import com.example.demo.entity.Apartment;
import com.example.demo.entity.Household;
import com.example.demo.entity.HouseholdMember;
import com.example.demo.entity.Resident;
import com.example.demo.entity.User;
import com.example.demo.enums.ApartmentType;
import com.example.demo.enums.ResidenceType;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.HouseholdMemberRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.JwtService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestDataSourceConfiguration.class)
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Transactional
class UserApartmentDetailIntegrationTests {
    @Autowired private MockMvc mvc;
    @Autowired private ApartmentRepository apartments;
    @Autowired private HouseholdRepository households;
    @Autowired private HouseholdMemberRepository members;
    @Autowired private ResidentRepository residents;
    @Autowired private UserRepository users;
    @Autowired private JwtService jwt;
    @Autowired private EntityManager entityManager;
    @Autowired private Clock projectClock;

    @Test
    void returnsTheCurrentHouseholdWithSerializableResidentDataForASignedResidentJwt() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Apartment apartment = new Apartment();
        apartment.setApartmentNumber("INT-R01-" + suffix);
        apartment.setRoomNumber("101");
        apartment.setType(ApartmentType.STANDARD);
        apartments.save(apartment);

        Resident resident = new Resident();
        resident.setFullName("Integration Resident");
        resident.setEmail(suffix + "@example.test");
        residents.save(resident);

        LocalDate start = LocalDate.now(projectClock).minusDays(1);
        Household household = new Household();
        household.setApartment(apartment);
        household.setStartDate(start);
        households.save(household);

        HouseholdMember member = new HouseholdMember();
        member.setHousehold(household);
        member.setResident(resident);
        member.setStartDate(start);
        member.setResidenceType(ResidenceType.THUONGTRU);
        members.save(member);

        User user = new User();
        user.setName("int-r01-" + suffix);
        user.setPassword("unused-test-fixture");
        user.setRole("RESIDENT");
        user.setActivation(true);
        user.setResidentId(resident.getId());
        users.save(user);
        entityManager.flush();
        entityManager.clear();

        String bearer = "Bearer " + jwt.generateToken(user.getName(), user.getRole());
        mvc.perform(get("/api/user/apartment-detail").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.apartment.apartmentNumber").value(apartment.getApartmentNumber()))
                .andExpect(jsonPath("$.residents.length()").value(1))
                .andExpect(jsonPath("$.residents[0].id").value(resident.getId().intValue()));
    }
}
