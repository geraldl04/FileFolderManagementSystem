package dev.al.internship.entity;


import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Data
//mos harro te heqesh created at , e kam vu per me ba prov i diqa
@Table(name = "file", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"filename", "path" , "statusi"  })
})
public class File {
    //cfare ka nje file ? ka emrin , madhesine , loactionin dhe tipin , pra nqs bej upload ca ehste imazh tekst etc
    //kto jane bazike ka te drejta mbi filet e tjr qe ndoshta shtohen me vone

    // nqs error beje int
    @Id
    @GeneratedValue(strategy  = GenerationType.IDENTITY)
    private Long id;

    private String filename ;

    private Long size ;

    private String type ;

    private String path ;

    private LocalDateTime createdAt = LocalDateTime.now();

    @Enumerated(EnumType.STRING)
    private fileStatus statusi = fileStatus.ACTIVE ;

    public enum fileStatus {
        ACTIVE ,
        DELETED
    }

    //po i shtoj keto qe me duhen per zipin
    @Column(name = "is_zip")
    private boolean zip = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    @JsonIgnore
    private User createdBy;


}
