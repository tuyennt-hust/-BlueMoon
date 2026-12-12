package com.example.demo.controller;

import com.example.demo.entity.User;
import com.example.demo.entity.ChangePasswordRequest;
import com.example.demo.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.example.demo.entity.Resident;
import com.example.demo.service.ResidentService;
import com.example.demo.service.ApartmentService;
import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin")
@CrossOrigin// Cho phép React truy cập API
public class AdminController {
    @Autowired
    private UserService userService;
    
    @Autowired
    private ResidentService residentService;

    @Autowired
    private ApartmentService apartmentService;


    @GetMapping("/home")
    public List<User> getAllUsers() {
        return userService.allUsers();
    }

    @GetMapping("/change-password")
    public Map<String, Object> getUserId(Principal principal) {
        User user = userService.findByName(principal.getName());
        return Map.of("userId", user.getId());
    }

    @PostMapping("/change-password")
    public ResponseEntity<Map<String, String>> changePassword(@RequestBody ChangePasswordRequest request, Principal principal) {
        String result = userService.changeOwnPassword(principal == null ? null : principal.getName(),
                request.getUserId(), request.getOldPassword(), request.getNewPassword());
        return "success".equals(result) ? ResponseEntity.ok(Map.of("message", result))
                : ResponseEntity.badRequest().body(Map.of("error", result));
    }
}
