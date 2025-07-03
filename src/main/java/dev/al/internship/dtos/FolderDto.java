package dev.al.internship.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class FolderDto {

    @NotBlank
    private String folderName;

    @Email
    private String folderPath;


}
