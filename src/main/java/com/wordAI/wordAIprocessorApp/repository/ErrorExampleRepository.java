package com.wordAI.wordAIprocessorApp.repository;

import com.wordAI.wordAIprocessorApp.entity.ErrorExample;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ErrorExampleRepository extends JpaRepository<ErrorExample, Long> {

    List<ErrorExample> findByUserId(Long userId);

    List<ErrorExample> findByErrorType(String errorType);
}