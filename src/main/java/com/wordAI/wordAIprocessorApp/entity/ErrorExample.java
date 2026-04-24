package com.wordAI.wordAIprocessorApp.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.util.Date;

@Entity
@Table(name = "error_examples")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErrorExample {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String originalText;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String correctedText;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String errorType;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(nullable = false)
    private Date createdDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
}