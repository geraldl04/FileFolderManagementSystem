package dev.al.internship.entity;


import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Data
public class Folder {


    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

//po mendoja qe te shtoja nje liste me file po meqe per mom spo kerkohet po e lej pa te

    private String folderName;

    private String path;

    private LocalDateTime createdAt = LocalDateTime.now();

}
