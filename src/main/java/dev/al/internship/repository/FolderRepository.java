package dev.al.internship.repository;

import dev.al.internship.entity.Folder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FolderRepository extends JpaRepository<Folder, Integer> {

    Folder findByPath(String path);

    Optional<Folder> findByFolderNameAndPath(String folderName, String path);

    Optional<Folder> findById(Long folderId) ;
}
