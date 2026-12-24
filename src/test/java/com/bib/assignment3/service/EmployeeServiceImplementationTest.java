package com.bib.assignment3.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.bib.assignment3.model.Department;
import com.bib.assignment3.model.Employee;
import com.bib.assignment3.repo.DepartmentRepository;
import com.bib.assignment3.repo.EmployeeRepository;

class EmployeeServiceImplementationTest {

    private final EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
    private final DepartmentRepository departmentRepository = mock(DepartmentRepository.class);
    private final PasswordEncoder passwordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
    private final EmployeeServiceImplementation employeeService =
            new EmployeeServiceImplementation(employeeRepository, departmentRepository, passwordEncoder);

    @Test
    void addEmployeeAssignsSelectedDepartments() {
        Department department = new Department();
        department.setId(7);
        when(departmentRepository.findAllById(Set.of(7))).thenReturn(List.of(department));

        Employee employee = new Employee();
        employee.setName("Team member");
        employee.setEmail("member@example.test");
        employee.setPassword("initial-password");
        employee.setRole("Member");

        employeeService.addEmployee(employee, List.of(7));

        assertEquals(Set.of(department), employee.getDept());
        verify(employeeRepository).save(employee);
    }

    @Test
    void addEmployeePreservesTheNewUserRole() {
        Employee employee = new Employee();
        employee.setName("Task user");
        employee.setEmail("user@example.test");
        employee.setPassword("initial-password");
        employee.setRole("User");

        employeeService.addEmployee(employee);

        assertEquals("User", employee.getRole());
        verify(employeeRepository).save(employee);
    }

    @Test
    void managerCanResetDepartmentMember() {
        Employee member = new Employee();
        member.setId(8);
        member.setEmail("member@example.test");
        member.setRole("Member");
        when(employeeRepository.existsDepartmentMemberForManager("manager@example.test", 8)).thenReturn(true);
        Employee manager = new Employee();
        manager.setId(7);
        manager.setEmail("manager@example.test");
        manager.setRole("Manager");
        when(employeeRepository.findByEmailIgnoreCase("manager@example.test")).thenReturn(Optional.of(manager));

        assertTrue(employeeService.canManagerResetPassword("manager@example.test", 8));
    }

    @Test
    void managerCanResetOwnPassword() {
        Employee manager = new Employee();
        manager.setId(7);
        manager.setEmail("manager@example.test");
        manager.setRole("Manager");
        when(employeeRepository.findByEmailIgnoreCase("manager@example.test")).thenReturn(Optional.of(manager));
        assertTrue(employeeService.canManagerResetPassword("manager@example.test", 7));
    }

    @Test
    void managerCannotResetAnotherManagersPassword() {
        Employee manager = new Employee();
        manager.setId(7);
        manager.setEmail("manager@example.test");
        manager.setRole("Manager");
        Employee otherManager = new Employee();
        otherManager.setId(9);
        otherManager.setRole("Manager");
        when(employeeRepository.findByEmailIgnoreCase("manager@example.test")).thenReturn(Optional.of(manager));

        assertFalse(employeeService.canManagerResetPassword("manager@example.test", 9));
    }

}
