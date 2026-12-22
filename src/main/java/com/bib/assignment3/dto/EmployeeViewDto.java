package com.bib.assignment3.dto;

public class EmployeeViewDto {

    private int id;
    private String name;
    private String email;
    private String role;
    private String dept_name;

    public EmployeeViewDto(int id, String name, String email, String role, String dept_name) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.role = role;
        this.dept_name = dept_name;
    }

    public String getName() {
        return name;
    }
    public void setName(String name) {
        this.name = name;
    }
    public String getEmail() {
        return email;
    }
    public void setEmail(String email) {
        this.email = email;
    }
    public String getDept_name() {
        return dept_name;
    }
    public void setDept_name(String dept_name) {
        this.dept_name = dept_name;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }
    
}
