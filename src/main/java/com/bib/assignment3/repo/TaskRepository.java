package com.bib.assignment3.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bib.assignment3.model.Task;

public interface TaskRepository extends JpaRepository<Task, Integer> {

    List<Task> findAllByUser_IdOrderByIdAsc(Integer userId);

    Optional<Task> findByIdAndUser_Id(Integer id, Integer userId);
}
