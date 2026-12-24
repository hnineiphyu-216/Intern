package com.bib.assignment3.service;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.bib.assignment3.dto.EmployeeViewDto;
import com.bib.assignment3.model.Department;
import com.bib.assignment3.model.Employee;
import com.bib.assignment3.repo.DepartmentRepository;
import com.bib.assignment3.repo.EmployeeRepository;

@Service
public class EmployeeServiceImplementation implements EmployeeService {

    private final PasswordEncoder passwordEncoder;
    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    
    public EmployeeServiceImplementation(EmployeeRepository employeeRepository,
                                         DepartmentRepository departmentRepository,
                                         PasswordEncoder passwordEncoder) {
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
        this.passwordEncoder = passwordEncoder;
    }

   @Override
   public List<EmployeeViewDto> allEmployee() {
      return employeeRepository.findAllEmployeeDetails();
   }

   public List<Employee> findEmployeeWithMemberRole() {
        return employeeRepository.findByRoleIgnoreCase("Member");
   }

   public List<Employee> findEmployeeWithManagerRole() {
        return employeeRepository.findByRoleIgnoreCase("Manager");
   }

   public List<Employee> findEmployeeWithUserRole() {
        return employeeRepository.findByRoleIgnoreCase("User");
   }

   @Override
   public List<EmployeeViewDto> departmentMembersForManager(String managerEmail) {
      return employeeRepository.findDepartmentMembersForManager(managerEmail);
   }

   @Override
   public boolean canManagerResetDepartmentMember(String managerEmail, Integer memberId) {
      return employeeRepository.existsDepartmentMemberForManager(managerEmail, memberId);
   }

   @Override
   public boolean canManagerResetPassword(String managerEmail, Integer employeeId) {
      Employee manager = employeeRepository.findByEmailIgnoreCase(managerEmail).orElse(null);
      if (manager == null || !"manager".equalsIgnoreCase(manager.getRole())) {
         return false;
      }
      if (manager.getId() == employeeId) {
         return true;
      }
      return employeeRepository.existsDepartmentMemberForManager(managerEmail, employeeId);
   }


   public void addEmployee(Employee e) {
      addEmployee(e, List.of());
   }

   @Override
   public void addEmployee(Employee e, List<Integer> departmentIds) {
      e.setRole(normalizeRole(e.getRole()));
      e.setPassword(passwordEncoder.encode(e.getPassword()));
      e.setDept(resolveDepartments(departmentIds));
      this.employeeRepository.save(e);
   }

   public Optional<Employee> findById(int id) {
      return employeeRepository.findById(id);
   }

   public void updateEmployee(Employee e) {
      Employee existing = employeeRepository.findById(e.getId())
         .orElseThrow(() -> new IllegalArgumentException("Employee not found: " + e.getId()));
      existing.setName(e.getName());
      existing.setEmail(e.getEmail());
      existing.setRole(normalizeRole(e.getRole()));
      employeeRepository.save(existing);
   }

   @Override
   public void updateEmployee(Employee e, List<Integer> departmentIds) {
      Employee existing = employeeRepository.findById(e.getId())
         .orElseThrow(() -> new IllegalArgumentException("Employee not found: " + e.getId()));
      existing.setName(e.getName());
      existing.setEmail(e.getEmail());
      existing.setRole(normalizeRole(e.getRole()));
      existing.setDept(resolveDepartments(departmentIds));
      employeeRepository.save(existing);
   }

   private Set<Department> resolveDepartments(List<Integer> departmentIds) {
      if (departmentIds == null || departmentIds.isEmpty()) {
         return new HashSet<>();
      }

      Set<Integer> uniqueIds = new HashSet<>(departmentIds);
      List<Department> departments = departmentRepository.findAllById(uniqueIds);
      if (departments.size() != uniqueIds.size()) {
         throw new IllegalArgumentException("One or more selected departments do not exist.");
      }
      return new HashSet<>(departments);
   }

   @Override
   public Optional<Employee> findById(Integer id) {
      return employeeRepository.findById(id);
   }

   @Override
   public Optional<Employee> findByEmailIgnoreCase(String email) {
      return employeeRepository.findByEmailIgnoreCase(email);
   }

   @Override
   public void dropEmployee(Integer id) {
      employeeRepository.deleteById(id);
   }

   private String normalizeRole(String role) {
      if (role == null || role.isBlank()) {
         return "Member";
      }
      String normalized = role.trim().replace("-", "_").replace("ROLE_", "").toUpperCase();
      return switch (normalized) {
         case "ADMIN" -> "Admin";
         case "MANAGER" -> "Manager";
         case "USER" -> "User";
         default -> "Member";
      };
   }
}
