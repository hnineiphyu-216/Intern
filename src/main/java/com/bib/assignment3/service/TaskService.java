package com.bib.assignment3.service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bib.assignment3.model.Employee;
import com.bib.assignment3.model.Task;
import com.bib.assignment3.model.TaskImport;
import com.bib.assignment3.dto.TaskImportDownload;
import com.bib.assignment3.dto.TaskImportSummary;
import com.bib.assignment3.repo.EmployeeRepository;
import com.bib.assignment3.repo.TaskImportRepository;
import com.bib.assignment3.repo.TaskRepository;

@Service
public class TaskService {

    private static final int MAX_IMPORT_ROWS = 10_000;
    private static final int MAX_IMPORT_BYTES = 10 * 1024 * 1024;
    private static final List<DateTimeFormatter> IMPORT_DATE_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("M/d/uuuu", Locale.US),
            DateTimeFormatter.ofPattern("M/d/uu", Locale.US),
            DateTimeFormatter.ofPattern("d-MMM-uuuu", Locale.US));

    private final TaskRepository taskRepository;
    private final TaskImportRepository taskImportRepository;
    private final EmployeeRepository employeeRepository;

    public TaskService(TaskRepository taskRepository, TaskImportRepository taskImportRepository,
                       EmployeeRepository employeeRepository) {
        this.taskRepository = taskRepository;
        this.taskImportRepository = taskImportRepository;
        this.employeeRepository = employeeRepository;
    }

    @Transactional(readOnly = true)
    public List<Task> findTasksForUser(String email) {
        Employee user = findUser(email);
        return taskRepository.findAllByUser_IdOrderByIdAsc(user.getId());
    }

    @Transactional(readOnly = true)
    public List<TaskImportSummary> findImportsForUser(String email) {
        Employee user = findUser(email);
        return taskImportRepository.findSummariesByUserId(user.getId());
    }

    @Transactional(readOnly = true)
    public TaskImportDownload findImportForUser(String email, Integer importId) {
        Employee user = findUser(email);
        TaskImport importedFile = taskImportRepository.findByIdAndUser_Id(importId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Imported file not found."));
        return new TaskImportDownload(importedFile.getFileName(), importedFile.getWorkbookData());
    }

    @Transactional(readOnly = true)
    public Task findTaskForUser(String email, Integer taskId) {
        Employee user = findUser(email);
        return taskRepository.findByIdAndUser_Id(taskId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Task not found."));
    }

    @Transactional
    public Task createTask(String email, String name, LocalDate startDate, LocalDate endDate) {
        Employee user = findUser(email);
        validateTask(name, startDate, endDate);

        Task task = new Task();
        task.setUser(user);
        setTaskValues(task, name, startDate, endDate);
        return taskRepository.save(task);
    }

    @Transactional
    public Task updateTask(String email, Integer taskId, String name,
                           LocalDate startDate, LocalDate endDate) {
        Employee user = findUser(email);
        validateTask(name, startDate, endDate);
        Task task = taskRepository.findByIdAndUser_Id(taskId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Task not found."));
        setTaskValues(task, name, startDate, endDate);
        return taskRepository.save(task);
    }

    @Transactional
    public void deleteTask(String email, Integer taskId) {
        Employee user = findUser(email);
        Task task = taskRepository.findByIdAndUser_Id(taskId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Task not found."));
        taskRepository.delete(task);
    }

    @Transactional
    public int importTasks(String email, String originalFileName, byte[] workbookData) throws IOException {
        Employee user = findUser(email);
        if (workbookData == null || workbookData.length == 0) {
            throw new IllegalArgumentException("The selected Excel file is empty.");
        }
        if (workbookData.length > MAX_IMPORT_BYTES) {
            throw new IllegalArgumentException("Excel import files cannot exceed 10 MB.");
        }
        String fileName = safeFileName(originalFileName);
        DataFormatter formatter = new DataFormatter(Locale.ROOT);
        List<Task> importedTasks = new ArrayList<>();
        Set<Integer> importedIds = new HashSet<>();

        try (ByteArrayInputStream input = new ByteArrayInputStream(workbookData);
             Workbook workbook = WorkbookFactory.create(input)) {
            if (workbook.getNumberOfSheets() == 0) {
                throw new IllegalArgumentException("The Excel workbook has no worksheets.");
            }
            Sheet sheet = workbook.getSheetAt(0);
            if (sheet.getLastRowNum() > MAX_IMPORT_ROWS) {
                throw new IllegalArgumentException("Excel import is limited to 10,000 rows.");
            }
            validateHeaders(sheet.getRow(0), formatter);

            for (int rowIndex = 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                if (isBlankRow(row, formatter)) {
                    continue;
                }

                try {
                    Integer id = parseId(row.getCell(0), formatter);
                    String name = cellText(row.getCell(1), formatter);
                    LocalDate startDate = parseDate(row.getCell(2), formatter);
                    LocalDate endDate = parseDate(row.getCell(3), formatter);
                    validateTask(name, startDate, endDate);

                    Task task;
                    if (id == null) {
                        task = new Task();
                        task.setUser(user);
                    } else {
                        if (!importedIds.add(id)) {
                            throw new IllegalArgumentException("Task ID " + id + " appears more than once.");
                        }
                        task = taskRepository.findByIdAndUser_Id(id, user.getId())
                                .orElseThrow(() -> new IllegalArgumentException(
                                        "Task ID " + id + " does not belong to your account."));
                    }
                    setTaskValues(task, name, startDate, endDate);
                    importedTasks.add(task);
                } catch (IllegalArgumentException exception) {
                    throw new IllegalArgumentException(
                            "Excel row " + (rowIndex + 1) + ": " + exception.getMessage(), exception);
                }
            }
        } catch (IllegalArgumentException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IOException("Could not read the Excel workbook. Upload a valid .xlsx file.", exception);
        }

        if (importedTasks.isEmpty()) {
            throw new IllegalArgumentException("The Excel workbook contains no task rows.");
        }
        taskRepository.saveAll(importedTasks);
        TaskImport importedFile = new TaskImport();
        importedFile.setUser(user);
        importedFile.setFileName(fileName);
        importedFile.setImportedAt(Instant.now());
        importedFile.setTaskCount(importedTasks.size());
        importedFile.setWorkbookData(workbookData);
        taskImportRepository.save(importedFile);
        return importedTasks.size();
    }

    @Transactional(readOnly = true)
    public byte[] exportTasks(String email) throws IOException {
        List<Task> tasks = findTasksForUser(email);
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Tasks");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("ID");
            header.createCell(1).setCellValue("Name");
            header.createCell(2).setCellValue("Start Date");
            header.createCell(3).setCellValue("End Date");

            int rowIndex = 1;
            for (Task task : tasks) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(task.getId());
                row.createCell(1).setCellValue(task.getName());
                row.createCell(2).setCellValue(task.getStartDate().toString());
                row.createCell(3).setCellValue(task.getEndDate().toString());
            }
            for (int column = 0; column < 4; column++) {
                sheet.autoSizeColumn(column);
            }
            workbook.write(output);
            return output.toByteArray();
        }
    }

    private Employee findUser(String email) {
        Employee user = employeeRepository.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new IllegalArgumentException("User account not found."));
        if (!"user".equalsIgnoreCase(user.getRole())) {
            throw new IllegalArgumentException("Only User accounts can manage tasks.");
        }
        return user;
    }

    private String safeFileName(String originalFileName) {
        if (originalFileName == null || originalFileName.isBlank()) {
            throw new IllegalArgumentException("The uploaded file must have a name.");
        }
        String normalized = originalFileName.trim().replace('\\', '/');
        String fileName = normalized.substring(normalized.lastIndexOf('/') + 1)
                .replaceAll("[\\p{Cntrl}]", "_");
        if (fileName.isBlank() || fileName.length() > 255) {
            throw new IllegalArgumentException("The uploaded file name is invalid or too long.");
        }
        return fileName;
    }

    private void validateTask(String name, LocalDate startDate, LocalDate endDate) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Task name is required.");
        }
        if (name.trim().length() > 150) {
            throw new IllegalArgumentException("Task name cannot exceed 150 characters.");
        }
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Start date and end date are required.");
        }
        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("End date cannot be before start date.");
        }
    }

    private void setTaskValues(Task task, String name, LocalDate startDate, LocalDate endDate) {
        task.setName(name.trim());
        task.setStartDate(startDate);
        task.setEndDate(endDate);
    }

    private void validateHeaders(Row header, DataFormatter formatter) {
        String[] expected = {"ID", "Name", "Start Date", "End Date"};
        if (header == null) {
            throw new IllegalArgumentException("The first row must contain ID, Name, Start Date, End Date headers.");
        }
        for (int column = 0; column < expected.length; column++) {
            if (!expected[column].equalsIgnoreCase(cellText(header.getCell(column), formatter))) {
                throw new IllegalArgumentException(
                        "The first row must contain ID, Name, Start Date, End Date headers in that order.");
            }
        }
    }

    private boolean isBlankRow(Row row, DataFormatter formatter) {
        if (row == null) {
            return true;
        }
        for (int column = 0; column < 4; column++) {
            if (!cellText(row.getCell(column), formatter).isBlank()) {
                return false;
            }
        }
        return true;
    }

    private String cellText(Cell cell, DataFormatter formatter) {
        return cell == null ? "" : formatter.formatCellValue(cell).trim();
    }

    private Integer parseId(Cell cell, DataFormatter formatter) {
        String value = cellText(cell, formatter);
        if (value.isBlank()) {
            return null;
        }
        try {
            int id = new BigDecimal(value).intValueExact();
            if (id <= 0) {
                throw new IllegalArgumentException("Task ID must be a positive whole number.");
            }
            return id;
        } catch (NumberFormatException | ArithmeticException exception) {
            throw new IllegalArgumentException("Task ID must be a positive whole number.", exception);
        }
    }

    private LocalDate parseDate(Cell cell, DataFormatter formatter) {
        if (cell == null) {
            throw new IllegalArgumentException("Start date and end date are required.");
        }
        if (cell.getCellType() == org.apache.poi.ss.usermodel.CellType.NUMERIC
                && DateUtil.isCellDateFormatted(cell)) {
            return cell.getLocalDateTimeCellValue().toLocalDate();
        }

        String value = cellText(cell, formatter);
        for (DateTimeFormatter dateFormat : IMPORT_DATE_FORMATS) {
            try {
                return LocalDate.parse(value, dateFormat);
            } catch (DateTimeParseException ignored) {
                // Try the next supported spreadsheet date format.
            }
        }
        throw new IllegalArgumentException("Dates must be valid Excel dates or use yyyy-MM-dd format.");
    }
}
