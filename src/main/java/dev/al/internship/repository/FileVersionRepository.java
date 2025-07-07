package dev.al.internship.repository;

import dev.al.internship.entity.File;
import dev.al.internship.entity.FileVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FileVersionRepository extends JpaRepository<FileVersion, Integer>  {

    //SELECT * FROM file_versions fv
    //JOIN files f ON fv.file_id = f.id
    //WHERE f.id = :fileId
    //ORDER BY fv.version_number ASC;
    //_ e detyron te shikoje brenda objektit file
    List<FileVersion> findByFile_IdOrderByVersionNumberDesc(Long fileId);
    List<FileVersion> findByFile_IdOrderByVersionNumberAsc(Long fileId);
    Optional<FileVersion> findTopByFile_IdOrderByVersionNumberDesc(Long fileId);
    FileVersion findById(Long id);
     List<FileVersion> findByFile(File file);




}
