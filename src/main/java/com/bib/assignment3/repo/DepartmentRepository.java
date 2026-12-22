package com.bib.assignment3.repo;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.bib.assignment3.model.Department;

@Repository
public interface DepartmentRepository extends JpaRepository<Department, Integer> {

    @Query("SELECT DISTINCT department FROM Employee manager JOIN manager.dept department "
        + "WHERE LOWER(manager.email) = LOWER(:managerEmail) AND LOWER(manager.role) = 'manager'")
    List<Department> findForManager(@Param("managerEmail") String managerEmail);

}
