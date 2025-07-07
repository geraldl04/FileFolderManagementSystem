package dev.al.internship.entity;

import jakarta.persistence.*;
import lombok.Data;


import java.time.LocalDateTime;

@Entity
@Table(name = "file_versions")
@Data
public class FileVersion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    //fetch lazy  , nuk do me bej load te gjithe objektin file , vetem kur ta kerkoj un fileVersion.getFile()
    //nje file mund te kete disa file versions un do e bej deri ne 5
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "file_id", nullable = false)
    private File file;                   //te mbaj si reference file id

    private Integer versionNumber;       //versionet
    private String path;           //Pathi per te shkuar te versioni

    private String filename;

    private LocalDateTime createdAt;

    private String operationType ;

    private String backupPath ;

}