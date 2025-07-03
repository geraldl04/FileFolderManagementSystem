package dev.al.internship.entity;


import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Data
public class Folder {


    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

//po mendoja qe te shtoja nje liste me file po meqe per mom spo kerkohet po e lej pa te

    private String folderName;

    private String path;

    private LocalDateTime createdAt = LocalDateTime.now();

    @Enumerated(EnumType.STRING)
    private folderStatus statusi = folderStatus.ACTIVE ;

    public enum folderStatus {
        ACTIVE ,
        DELETED
    }

}
