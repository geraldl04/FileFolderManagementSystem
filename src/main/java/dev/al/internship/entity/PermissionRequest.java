package dev.al.internship.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Data
public class PermissionRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id ;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "derguesi", nullable = false)
    @JsonIgnore
    private User derguesi ;

    private Long targetId ;
    private String targetType ;


    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pronari", nullable = false)
    @JsonIgnore
    private User owner ;

    @Enumerated(EnumType.STRING)
    private Status status = Status.PENDING;

    private LocalDateTime createdAt = LocalDateTime.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_request_id")
    @JsonIgnore
    private PermissionRequest parentRequest;

    public enum Status {
        PENDING,
        APPROVED,
        DENIED
    }
}
