package dev.al.internship.repository;

import dev.al.internship.entity.Folder;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FolderRepository extends JpaRepository<Folder, Integer> {

    Folder findByPath(String path);

}
