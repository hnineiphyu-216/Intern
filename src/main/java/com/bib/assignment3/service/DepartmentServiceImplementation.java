package com.bib.assignment3.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.bib.assignment3.model.Department;
import com.bib.assignment3.repo.DepartmentRepository;

@Service
public class DepartmentServiceImplementation implements DepartmentService {

    private final DepartmentRepository departmentRepository;
    
    public DepartmentServiceImplementation(DepartmentRepository departmentRepository) {
        this.departmentRepository = departmentRepository;
    }

    public List<Department> allDepartment(){
        return departmentRepository.findAll();
    }

    @Override
    public List<Department> departmentsForManager(String managerEmail) {
        return departmentRepository.findForManager(managerEmail);
    }

    @Override
    public void createDepartment(String departmentName) {
        if (departmentName == null || departmentName.isBlank()) {
            throw new IllegalArgumentException("Department name is required.");
        }

        String normalizedName = departmentName.trim();
        if (normalizedName.length() > 150) {
            throw new IllegalArgumentException("Department name cannot exceed 150 characters.");
        }
        boolean alreadyExists = departmentRepository.findAll().stream()
                .anyMatch(department -> department.getDept_name().equalsIgnoreCase(normalizedName));
        if (alreadyExists) {
            throw new IllegalArgumentException("A department with this name already exists.");
        }

        Department department = new Department();
        department.setDept_name(normalizedName);
        departmentRepository.save(department);
    }

}
