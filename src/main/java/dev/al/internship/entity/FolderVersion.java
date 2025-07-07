package dev.al.internship.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "folder_versions")
@Data
public class FolderVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    //fetch lazy  , nuk do me bej load te gjithe objektin file , vetem kur ta kerkoj un fileVersion.getFile()
    //nje file mund te kete disa file versions un do e bej deri ne 5
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "folder_id", nullable = false)
    private Folder folder ;                   //te mbaj si reference file id

    private Integer versionNumber;       //versionet
    private String path;           //Pathi per te shkuar te versioni

    private String folderName;

    private LocalDateTime createdAt;

    private String backupPath ;

    private String operationType ;

}
