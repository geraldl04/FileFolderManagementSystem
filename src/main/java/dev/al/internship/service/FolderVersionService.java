package dev.al.internship.service;



import dev.al.internship.entity.Folder;
import dev.al.internship.entity.FolderVersion;

import java.nio.file.Path;
import java.util.List;

public interface FolderVersionService {
    FolderVersion createVersion(Folder folder, String operationType);

    void rollbackToVersion(Long folderId , int versionNumber);

    List<Path> copyFolderRecursive(Path source , Path target) ;
}
