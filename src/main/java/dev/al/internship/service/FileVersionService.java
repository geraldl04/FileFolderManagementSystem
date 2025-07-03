package dev.al.internship.service;


import dev.al.internship.entity.File;
import dev.al.internship.entity.FileVersion;

public interface FileVersionService {
    FileVersion createVersion(File file, String operationType);

    void rollbackToVersion(Long fileId , int versionNumber);
}
