package dev.al.internship.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class PermissionRequestDto {
    private Long id;
    private Long targetId;
    private String targetType;
    private String status;
    //mos te kem dhe permission handler dhe permission request po te mbaj vetem nje dto te shtoj nje user
    //ketu e te shoh si mund ta implementoj .

    private String user ;
}
