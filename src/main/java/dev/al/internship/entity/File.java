package dev.al.internship.entity;


import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Data
public class File {
    //cfare ka nje file ? ka emrin , madhesine , loactionin dhe tipin , pra nqs bej upload ca ehste imazh tekst etc
    //kto jane bazike ka te drejta mbi filet e tjr qe ndoshta shtohen me vone

    // nqs error beje int
    @Id
    @GeneratedValue(strategy  = GenerationType.IDENTITY)
    private Long id;


    @Column(unique = true)
    private String filename ;

    private Long size ;

    private String type ;

    private String path ;

    private LocalDateTime createdAt = LocalDateTime.now();

}
