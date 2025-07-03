package dev.al.internship.service;

import dev.al.internship.entity.Folder;

public interface FolderService {

    Folder createFolder(String path);

    Folder renameFolder(String path, String newName);

    void deleteFolder(String path);

    Folder moveFolder(String currentPath, String destinationPath);

}
