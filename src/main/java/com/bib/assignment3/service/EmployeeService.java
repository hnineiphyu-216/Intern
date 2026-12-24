package com.bib.assignment3.service;

import java.util.List;
import java.util.Optional;

import com.bib.assignment3.dto.EmployeeViewDto;
import com.bib.assignment3.model.Employee;

public interface EmployeeService {

    List<EmployeeViewDto> allEmployee();

    List<Employee> findEmployeeWithMemberRole();

    List<Employee> findEmployeeWithManagerRole();

    List<Employee> findEmployeeWithUserRole();

    List<EmployeeViewDto> departmentMembersForManager(String managerEmail);

    boolean canManagerResetDepartmentMember(String managerEmail, Integer memberId);

    boolean canManagerResetPassword(String managerEmail, Integer employeeId);

    void addEmployee(Employee e);

    void addEmployee(Employee e, List<Integer> departmentIds);

    Optional<Employee> findById(Integer id);

    Optional<Employee> findByEmailIgnoreCase(String email);

    void updateEmployee(Employee e);

    void updateEmployee(Employee e, List<Integer> departmentIds);

    void dropEmployee(Integer id);
}
