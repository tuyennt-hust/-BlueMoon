package com.example.demo.controller;

import com.example.demo.dto.ApartmentDTO;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.Resident;
import com.example.demo.service.ApartmentService;
import com.example.demo.service.ResidentService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;

@Controller
@RequestMapping("/api/admin/apartment-list")
public class AdminListApartmentController {
    @Autowired
    private ApartmentService apartmentService;

    @Autowired
    private ResidentService residentService;

    // API lấy danh sách tất cả căn hộ
    @GetMapping
    public ResponseEntity<List<Apartment>> getAllApartments() {
        List<Apartment> apartments = apartmentService.getAllApartments();
        return ResponseEntity.ok(apartments);
    }

    // API thêm căn hộ mới
    @PostMapping("/add-apartment")
    public ResponseEntity<String> addApartment(@Valid @RequestBody ApartmentDTO apartmentDTO) {
        apartmentService.saveApartment(apartmentDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body("Apartment created successfully");
    }

    @GetMapping("/residents/{apartmentId}")
    public ResponseEntity<Set<Resident>> getResidentsByApartment(@PathVariable Long apartmentId) {
        Optional<Apartment> apartment = apartmentService.getApartmentById(apartmentId);
        if (apartment.isPresent()) {
            Set<Long> residentIds = new HashSet<>(apartment.get().getResidentIds());
            Set<Resident> residents = residentService.findByIdIn(residentIds);
            return ResponseEntity.ok(residents);
        } else {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Collections.emptySet());
        }
    }

    @GetMapping("/edit-apartment/{id}")
    public ResponseEntity<Apartment> getApartmentById(@PathVariable("id") Long id) {
        Optional<Apartment> apartmentOpt = apartmentService.getApartmentById(id);
        return apartmentOpt.map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }
    
    @PostMapping("/edit-apartment")
    public ResponseEntity<String> updateApartment(@Valid @RequestBody ApartmentDTO apartmentDTO) {
        if (apartmentDTO.getId() == null) {
            return ResponseEntity.badRequest().body("Apartment ID is required");
        }
        if (apartmentService.getApartmentById(apartmentDTO.getId()).isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Apartment not found");
        }
        try {
            apartmentService.updateApartment(apartmentDTO);
            return ResponseEntity.ok("Apartment updated successfully");
        } catch (IllegalStateException exception) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(exception.getMessage());
        }
    }

    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Void> deleteApartment(@PathVariable Long id) {
        try {
            apartmentService.deleteApartment(id);
            return ResponseEntity.noContent().build();
        } catch (IllegalStateException exception) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
    }
}
