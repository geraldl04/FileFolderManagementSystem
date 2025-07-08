package dev.al.internship.repository;

import dev.al.internship.entity.File;
import dev.al.internship.entity.Folder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;


import java.util.List;
import java.util.Optional;

@Repository
public interface FileRepository extends JpaRepository<File, Long> {

    //e njejte me SELECT * FROM file WHERE name = ? , perdorim optional ne rastet kur kthen null , per t shtuar
    //throw exception , map , dhe jap vlere default
    Optional<File> findByFilename(String name);

    //e njejte me DELETE FROM file WHERE name = ?
    void deleteByFilename(String name);

    Optional<File> findByPath(String path);

    File deleteByPath(String string);

    Optional<File> findById(Long id);

    Optional<File> findByFilenameAndPath(String filename, String path);

    void deleteById(Long id);

    //List<File> findAllByPathStartingWith(String string);

    @Query("SELECT f FROM File f WHERE f.path LIKE CONCAT(:path, '%')")
    List<File> findAllByPathStartingWith(String path);

    Optional<File> findByPathAndStatusi(String string, File.fileStatus fileStatus);

    Optional<File> findByPathAndFilenameAndStatusi(String restoredPath , String filename, File.fileStatus fileStatus);
}