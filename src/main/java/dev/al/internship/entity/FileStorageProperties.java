package dev.al.internship.entity;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component //detekton custom beans pra objektet qe i kemi definuar ne
@ConfigurationProperties(prefix = "file") //e lidh me properties qe fillojne me kete prefix (binds it)
//pra kjo klase do kete automatikisht vlerat qe do marre nga app properties
@Data
public class FileStorageProperties {

    private String backupPath ;
    private String rootPath;
    private Boolean allowUserDirs;
    private String maxUploadSize;


}