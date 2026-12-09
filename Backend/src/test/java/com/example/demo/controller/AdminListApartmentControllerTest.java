package com.example.demo.controller;

import com.example.demo.dto.ApartmentDTO;
import com.example.demo.entity.Apartment;
import com.example.demo.service.ApartmentService;
import com.example.demo.service.ResidentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminListApartmentControllerTest {
    @Mock private ApartmentService apartmentService;
    @Mock private ResidentService residentService;
    @InjectMocks private AdminListApartmentController controller;

    @Test
    void changingLinkedApartmentNumberReturnsConflict() {
        when(apartmentService.getApartmentById(7L)).thenReturn(Optional.of(new Apartment()));
        doThrow(new IllegalStateException("Apartment number is linked to historical data"))
                .when(apartmentService).updateApartment(any(ApartmentDTO.class));
        ApartmentDTO request = new ApartmentDTO();
        request.setId(7L);

        var response = controller.updateApartment(request);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    }
}
