package com.bib.assignment3.controller;

import java.io.IOException;
import java.security.Principal;
import java.time.LocalDate;
import java.util.Locale;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.bib.assignment3.dto.TaskImportDownload;
import com.bib.assignment3.model.Task;
import com.bib.assignment3.service.TaskService;

@Controller
@RequestMapping("/tasks")
public class TaskController {

    private static final MediaType XLSX_MEDIA_TYPE =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping
    public String listTasks(Principal principal, Model model) {
        model.addAttribute("tasks", taskService.findTasksForUser(principal.getName()));
        model.addAttribute("importedFiles", taskService.findImportsForUser(principal.getName()));
        return "user/tasks";
    }

    @GetMapping("/new")
    public String createTaskPage(Model model) {
        model.addAttribute("task", new Task());
        model.addAttribute("formAction", "/tasks");
        model.addAttribute("formTitle", "Create task");
        return "user/task-form";
    }

    @PostMapping
    public String createTask(Principal principal,
                             @RequestParam String name,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
                             RedirectAttributes redirectAttributes) {
        try {
            taskService.createTask(principal.getName(), name, startDate, endDate);
            redirectAttributes.addFlashAttribute("taskMessage", "Task created successfully.");
            return "redirect:/tasks";
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("taskError", exception.getMessage());
            return "redirect:/tasks/new";
        }
    }

    @GetMapping("/{id}/edit")
    public String editTaskPage(@PathVariable Integer id, Principal principal, Model model,
                               RedirectAttributes redirectAttributes) {
        try {
            model.addAttribute("task", taskService.findTaskForUser(principal.getName(), id));
            model.addAttribute("formAction", "/tasks/" + id);
            model.addAttribute("formTitle", "Edit task");
            return "user/task-form";
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("taskError", exception.getMessage());
            return "redirect:/tasks";
        }
    }

    @PostMapping("/{id}")
    public String updateTask(@PathVariable Integer id, Principal principal,
                             @RequestParam String name,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
                             RedirectAttributes redirectAttributes) {
        try {
            taskService.updateTask(principal.getName(), id, name, startDate, endDate);
            redirectAttributes.addFlashAttribute("taskMessage", "Task updated successfully.");
            return "redirect:/tasks";
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("taskError", exception.getMessage());
            return "redirect:/tasks/" + id + "/edit";
        }
    }

    @PostMapping("/{id}/delete")
    public String deleteTask(@PathVariable Integer id, Principal principal,
                             RedirectAttributes redirectAttributes) {
        try {
            taskService.deleteTask(principal.getName(), id);
            redirectAttributes.addFlashAttribute("taskMessage", "Task deleted successfully.");
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("taskError", exception.getMessage());
        }
        return "redirect:/tasks";
    }

    @PostMapping("/import")
    public String importTasks(Principal principal, @RequestParam("file") MultipartFile file,
                              RedirectAttributes redirectAttributes) {
        if (file.isEmpty() || file.getOriginalFilename() == null
                || !file.getOriginalFilename().toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            redirectAttributes.addFlashAttribute("taskError", "Select a non-empty .xlsx file to import.");
            return "redirect:/tasks";
        }
        try {
            int importedCount = taskService.importTasks(
                    principal.getName(), file.getOriginalFilename(), file.getBytes());
            redirectAttributes.addFlashAttribute("taskMessage",
                    importedCount + " task row(s) imported successfully.");
        } catch (IllegalArgumentException | IOException exception) {
            redirectAttributes.addFlashAttribute("taskError", exception.getMessage());
        }
        return "redirect:/tasks";
    }

    @GetMapping("/imports/{id}/download")
    public ResponseEntity<ByteArrayResource> downloadImportedFile(
            @PathVariable Integer id, Principal principal) {
        TaskImportDownload importedFile = taskService.findImportForUser(principal.getName(), id);
        byte[] file = importedFile.workbookData();
        return ResponseEntity.ok()
                .contentType(XLSX_MEDIA_TYPE)
                .contentLength(file.length)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(importedFile.fileName()).build().toString())
                .body(new ByteArrayResource(file));
    }

    @GetMapping("/export")
    public ResponseEntity<ByteArrayResource> exportTasks(Principal principal) throws IOException {
        byte[] workbook = taskService.exportTasks(principal.getName());
        return ResponseEntity.ok()
                .contentType(XLSX_MEDIA_TYPE)
                .contentLength(workbook.length)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("tasks.xlsx").build().toString())
                .body(new ByteArrayResource(workbook));
    }
}
