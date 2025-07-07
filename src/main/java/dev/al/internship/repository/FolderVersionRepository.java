package dev.al.internship.repository;

import dev.al.internship.entity.FileVersion;
import dev.al.internship.entity.FolderVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FolderVersionRepository extends JpaRepository<FolderVersion, Integer> {

    List<FolderVersion> findByFolder_IdOrderByVersionNumberDesc(Long fileId);

    List<FolderVersion> findByFolder_IdOrderByVersionNumberAsc(Long fileId);

    Optional<FolderVersion> findTopByFolder_IdOrderByVersionNumberDesc(Long fileId);

    Optional<FolderVersion> findByFolder_IdAndVersionNumber(Long folderId,  int versionNumber);

    void deleteByFolderId(Long folderId);

}
