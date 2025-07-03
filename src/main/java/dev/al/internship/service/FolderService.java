package dev.al.internship.service;

import dev.al.internship.dtos.FileDto;
import dev.al.internship.dtos.FolderDto;
import dev.al.internship.entity.Folder;

import java.util.List;

public interface FolderService {

    Folder createFolder(String path);

    Folder renameFolder(String path, String newName);

    void deleteFolder(String path);

    Folder moveFolder(String currentPath, String destinationPath);

    List<FolderDto> getFolders(Long folderId) ;

    List<FileDto> getFiles(Long folderId) ;

    void ktheFolderNeZip(String sourceDirPath) ;


}
