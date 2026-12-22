package com.bib.assignment3.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.bib.assignment3.dto.EmployeeViewDto;
import com.bib.assignment3.model.Employee;

@Repository
public interface EmployeeRepository extends JpaRepository<Employee, Integer>{

    Optional<Employee> findByEmailIgnoreCase(String email);

    @Query("SELECT new com.bib.assignment3.dto.EmployeeViewDto("
        + "e.id, e.name, e.email, e.role, d.dept_name) FROM Employee e LEFT JOIN e.dept d")
    List<EmployeeViewDto> findAllEmployeeDetails();

    @Query("SELECT DISTINCT new com.bib.assignment3.dto.EmployeeViewDto("
        + "member.id, member.name, member.email, member.role, department.dept_name) "
        + "FROM Employee manager JOIN manager.dept managerDepartment "
        + "CROSS JOIN Employee member JOIN member.dept department "
        + "WHERE LOWER(manager.email) = LOWER(:managerEmail) "
        + "AND LOWER(manager.role) = 'manager' "
        + "AND department.id = managerDepartment.id "
        + "AND LOWER(member.role) = 'member'")
    List<EmployeeViewDto> findDepartmentMembersForManager(@Param("managerEmail") String managerEmail);

    @Query("SELECT CASE WHEN COUNT(member.id) > 0 THEN true ELSE false END "
        + "FROM Employee manager JOIN manager.dept managerDepartment "
        + "CROSS JOIN Employee member JOIN member.dept department "
        + "WHERE LOWER(manager.email) = LOWER(:managerEmail) "
        + "AND LOWER(manager.role) = 'manager' "
        + "AND department.id = managerDepartment.id "
        + "AND LOWER(member.role) = 'member' "
        + "AND member.id = :memberId")
    boolean existsDepartmentMemberForManager(@Param("managerEmail") String managerEmail,
                                              @Param("memberId") Integer memberId);

    @Query("SELECT e FROM Employee e WHERE e.role = :role ")
    List<Employee> findByRole(@Param("role") String role);

    List<Employee> findByRoleIgnoreCase(String role);

}
