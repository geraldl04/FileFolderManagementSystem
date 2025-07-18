package dev.al.internship.entity;


import com.fasterxml.jackson.annotation.JsonIgnore;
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    @JsonIgnore
    //perdor kete json ignore , sepse meqe
    //ne disa kam kthyer Folder dhe jo folderDto , dhe folderi ka lazy type te useri-t . pra
    //eshte nje proxy dhe jo nje objekt fully loaded , dhe kur jackson tenton ta serializoje
    //konfuzohet nga ByteBuddyInterceptor  , ndersa json ignore i thote injoroje kete fushe mos
    //e serializo
    private User createdBy;


}
