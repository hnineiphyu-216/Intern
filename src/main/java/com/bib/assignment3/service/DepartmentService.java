package com.bib.assignment3.service;

import java.util.List;

import com.bib.assignment3.model.Department;

public interface DepartmentService {

    List<Department> allDepartment();

    List<Department> departmentsForManager(String managerEmail);

    void createDepartment(String departmentName);

}
