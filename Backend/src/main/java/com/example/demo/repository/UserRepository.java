package com.example.demo.repository;

import com.example.demo.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    User findByName(String name);
    boolean existsByName(String name);
    @Query("select u.role from User u")
    List<String> findStoredRoles();
    List<User> findByRole(String role);
    List<User> findAllByResidentIdIn(List<Long> residentIds);
    List<User> findByActivation(Boolean activation);
}
