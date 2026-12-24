package com.bib.assignment3.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import com.bib.assignment3.model.Employee;
import com.bib.assignment3.model.Task;
import com.bib.assignment3.repo.EmployeeRepository;
import com.bib.assignment3.model.TaskImport;
import com.bib.assignment3.repo.TaskImportRepository;
import com.bib.assignment3.repo.TaskRepository;

class TaskServiceTest {

    private final TaskRepository taskRepository = mock(TaskRepository.class);
    private final TaskImportRepository taskImportRepository = mock(TaskImportRepository.class);
    private final EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
    private final TaskService taskService =
            new TaskService(taskRepository, taskImportRepository, employeeRepository);

    @Test
    void createsTaskOwnedByAuthenticatedUser() {
        Employee user = user(11);
        when(employeeRepository.findByEmailIgnoreCase("user@example.test")).thenReturn(Optional.of(user));

        taskService.createTask("user@example.test", "Prepare report",
                LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-05"));

        org.mockito.ArgumentCaptor<Task> taskCaptor = org.mockito.ArgumentCaptor.forClass(Task.class);
        verify(taskRepository).save(taskCaptor.capture());
        assertEquals(user, taskCaptor.getValue().getUser());
        assertEquals("Prepare report", taskCaptor.getValue().getName());
        assertEquals(LocalDate.parse("2026-12-01"), taskCaptor.getValue().getStartDate());
    }

    @Test
    void rejectsOtherRolesAndInvalidDateRanges() {
        Employee member = user(12);
        member.setRole("Member");
        when(employeeRepository.findByEmailIgnoreCase("member@example.test")).thenReturn(Optional.of(member));

        assertThrows(IllegalArgumentException.class,
                () -> taskService.findTasksForUser("member@example.test"));
        verify(taskRepository, never()).findAllByUser_IdOrderByIdAsc(12);

        Employee user = user(13);
        when(employeeRepository.findByEmailIgnoreCase("user@example.test")).thenReturn(Optional.of(user));
        assertThrows(IllegalArgumentException.class,
                () -> taskService.createTask("user@example.test", "Invalid dates",
                        LocalDate.parse("2026-12-05"), LocalDate.parse("2026-12-01")));
        verify(taskRepository, never()).save(org.mockito.ArgumentMatchers.any(Task.class));
    }

    @Test
    void importsRowsWithBlankIdsAsTasksForCurrentUser() throws Exception {
        Employee user = user(14);
        when(employeeRepository.findByEmailIgnoreCase("user@example.test")).thenReturn(Optional.of(user));
        AtomicReference<Task> importedTask = new AtomicReference<>();
        when(taskRepository.saveAll(org.mockito.ArgumentMatchers.<Task>anyList()))
                .thenAnswer(invocation -> {
                    List<Task> tasks = invocation.getArgument(0);
                    importedTask.set(tasks.get(0));
                    return tasks;
                });
        ByteArrayOutputStream workbookBytes = new ByteArrayOutputStream();
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            var sheet = workbook.createSheet("Tasks");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("ID");
            header.createCell(1).setCellValue("Name");
            header.createCell(2).setCellValue("Start Date");
            header.createCell(3).setCellValue("End Date");
            Row row = sheet.createRow(1);
            row.createCell(1).setCellValue("Imported task");
            row.createCell(2).setCellValue("2026-12-01");
            row.createCell(3).setCellValue("2026-12-03");
            workbook.write(workbookBytes);
        }

        byte[] fileContents = workbookBytes.toByteArray();
        int imported = taskService.importTasks("user@example.test", "tasks.xlsx", fileContents);

        assertEquals(1, imported);
        verify(taskRepository).saveAll(org.mockito.ArgumentMatchers.<Task>anyList());
        assertEquals(user, importedTask.get().getUser());
        assertEquals("Imported task", importedTask.get().getName());
        assertEquals(LocalDate.parse("2026-12-01"), importedTask.get().getStartDate());
        org.mockito.ArgumentCaptor<TaskImport> importCaptor =
                org.mockito.ArgumentCaptor.forClass(TaskImport.class);
        verify(taskImportRepository).save(importCaptor.capture());
        assertEquals(user, importCaptor.getValue().getUser());
        assertEquals("tasks.xlsx", importCaptor.getValue().getFileName());
        assertEquals(1, importCaptor.getValue().getTaskCount());
        assertTrue(java.util.Arrays.equals(fileContents, importCaptor.getValue().getWorkbookData()));
    }

    @Test
    void refusesToImportTaskIdsNotOwnedByCurrentUser() throws Exception {
        Employee user = user(15);
        when(employeeRepository.findByEmailIgnoreCase("user@example.test")).thenReturn(Optional.of(user));
        when(taskRepository.findByIdAndUser_Id(99, 15)).thenReturn(Optional.empty());
        ByteArrayOutputStream workbookBytes = new ByteArrayOutputStream();
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            var sheet = workbook.createSheet("Tasks");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("ID");
            header.createCell(1).setCellValue("Name");
            header.createCell(2).setCellValue("Start Date");
            header.createCell(3).setCellValue("End Date");
            Row row = sheet.createRow(1);
            row.createCell(0).setCellValue(99);
            row.createCell(1).setCellValue("Foreign task");
            row.createCell(2).setCellValue("2026-12-01");
            row.createCell(3).setCellValue("2026-12-03");
            workbook.write(workbookBytes);
        }

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> taskService.importTasks("user@example.test", "foreign.xlsx", workbookBytes.toByteArray()));

        assertTrue(exception.getMessage().contains("does not belong to your account"));
        verify(taskRepository, never()).saveAll(anyList());
        verify(taskImportRepository, never()).save(org.mockito.ArgumentMatchers.any(TaskImport.class));
    }

    @Test
    void exportsTaskColumnsAndOnlyTheCurrentUsersRows() throws Exception {
        Employee user = user(16);
        Task task = new Task();
        task.setId(42);
        task.setName("Exported task");
        task.setStartDate(LocalDate.parse("2026-12-01"));
        task.setEndDate(LocalDate.parse("2026-12-05"));
        task.setUser(user);
        when(employeeRepository.findByEmailIgnoreCase("user@example.test")).thenReturn(Optional.of(user));
        when(taskRepository.findAllByUser_IdOrderByIdAsc(16)).thenReturn(List.of(task));

        byte[] export = taskService.exportTasks("user@example.test");

        try (var workbook = WorkbookFactory.create(new ByteArrayInputStream(export))) {
            var sheet = workbook.getSheetAt(0);
            assertEquals("ID", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("Name", sheet.getRow(0).getCell(1).getStringCellValue());
            assertEquals("Start Date", sheet.getRow(0).getCell(2).getStringCellValue());
            assertEquals("End Date", sheet.getRow(0).getCell(3).getStringCellValue());
            assertEquals(42, (int) sheet.getRow(1).getCell(0).getNumericCellValue());
            assertEquals("Exported task", sheet.getRow(1).getCell(1).getStringCellValue());
            assertEquals("2026-12-01", sheet.getRow(1).getCell(2).getStringCellValue());
        }
        verify(taskRepository).findAllByUser_IdOrderByIdAsc(16);
    }

    private Employee user(int id) {
        Employee user = new Employee();
        user.setId(id);
        user.setEmail("user@example.test");
        user.setRole("User");
        return user;
    }
}
