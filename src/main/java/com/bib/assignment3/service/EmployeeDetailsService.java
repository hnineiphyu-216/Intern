package com.bib.assignment3.service;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.bib.assignment3.model.Employee;
import com.bib.assignment3.repo.EmployeeRepository;

@Service
public class EmployeeDetailsService implements UserDetailsService {
    
    private final EmployeeRepository employeeRepository;

    public EmployeeDetailsService(EmployeeRepository employeeRepository) {
        this.employeeRepository = employeeRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
            Employee e = employeeRepository.findByEmailIgnoreCase(email.trim()).orElseThrow(() -> new UsernameNotFoundException("User not found with : "+email));
            String role = normalizeRole(e.getRole());
            return org.springframework.security.core.userdetails.User
                                        .withUsername(e.getEmail())
                                        .password(e.getPassword())
                                        .roles(role)
                                        .build();
    }

    private String normalizeRole(String role) {
        if (role == null || role.isBlank()) {
            return "MEMBER";
        }
        String normalized = role.trim().toUpperCase().replace("ROLE_", "");
        return normalized.equals("ADMIN") || normalized.equals("MANAGER")
                || normalized.equals("MEMBER") || normalized.equals("USER")
                ? normalized
                : "MEMBER";
    }
}
