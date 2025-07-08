package dev.al.internship.repository;

import dev.al.internship.entity.Folder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FolderRepository extends JpaRepository<Folder, Integer> {

    Folder findByPath(String path);

    Optional<Folder> findByFolderNameAndPath(String folderName, String path);

    Optional<Folder> findById(Long folderId) ;

//me merr foldera qe e kan pathin si STring path , dhe pjesa e fundit te jete si te doje
    @Query("SELECT f FROM Folder f WHERE f.path LIKE CONCAT(:path, '%')")
    List<Folder> findAllByPathStartingWith(String path);

    Optional<Folder> findByPathAndStatusi(String path, Folder.folderStatus status);


    Optional<Folder> findByPathAndFolderNameAndStatusi(String path, String folderName, Folder.folderStatus statusi);


    List<Folder> findAllByPathStartingWithAndStatusi(String string, Folder.folderStatus folderStatus);
}
