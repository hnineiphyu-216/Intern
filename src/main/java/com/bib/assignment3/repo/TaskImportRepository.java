package com.bib.assignment3.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.bib.assignment3.dto.TaskImportSummary;
import com.bib.assignment3.model.TaskImport;

public interface TaskImportRepository extends JpaRepository<TaskImport, Integer> {

    @Query("SELECT new com.bib.assignment3.dto.TaskImportSummary(importedFile.id, importedFile.fileName, "
            + "importedFile.importedAt, importedFile.taskCount) "
            + "FROM TaskImport importedFile WHERE importedFile.user.id = :userId "
            + "ORDER BY importedFile.importedAt DESC")
    List<TaskImportSummary> findSummariesByUserId(@Param("userId") Integer userId);

    Optional<TaskImport> findByIdAndUser_Id(Integer id, Integer userId);
}
