package dev.al.internship.serviceImpl;

import dev.al.internship.entity.*;
import dev.al.internship.repository.FileRepository;
import dev.al.internship.repository.FolderRepository;
import dev.al.internship.repository.FolderVersionRepository;
import dev.al.internship.service.AuditLogService;
import dev.al.internship.service.FolderVersionService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.support.ReplaceOverride;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class FolderVersionServiceImpl implements FolderVersionService {

    private final FolderVersionRepository folderVersionRepository;

    private final FolderRepository folderRepository;


    private final FileStorageProperties fileStorageProperties;


    private final FileRepository fileRepository;

//    @Autowired
//    private final FolderServiceImpl folderServiceImpl;
    //ikjo me shkaktote circular problem

    private final AuditLogService auditLogService;

    private static final int MAX_VERSIONS = 5;


    @Override
    public FolderVersion createVersion(Folder folder , String operationType){

        List<FolderVersion> versionet = folderVersionRepository.findByFolder_IdOrderByVersionNumberAsc(folder.getId());

        if(versionet.size() >= MAX_VERSIONS) {
            //te marr versionin 1
            FolderVersion versioniIpare = versionet.get(0);
            folderVersionRepository.delete(versioniIpare);

        }
//te marr versionin e fundit ne menyre qe kur te shtoj nje tjeter ta incrementoj
        int latestVersion = folderVersionRepository
                .findTopByFolder_IdOrderByVersionNumberDesc(folder.getId())
                .map(FolderVersion::getVersionNumber)
                .orElse(0);
//ta shtoj kete version

        int newVersionNumber = latestVersion + 1;


        String originalFilename = folder.getFolderName();
        String extension = "";

        int dotIndex = originalFilename.lastIndexOf('.');
        if (dotIndex != -1) {
            extension = originalFilename.substring(dotIndex);
            originalFilename = originalFilename.substring(0, dotIndex);
        }

        String versionedFilename = originalFilename + "_v" + newVersionNumber + extension;

        Path backupFolder = Paths.get(fileStorageProperties.getBackupPath()).normalize();
        Path backupPath = backupFolder.resolve(versionedFilename);

        FolderVersion version = new FolderVersion();
        version.setFolder(folder);
        version.setFolderName(folder.getFolderName());
        version.setPath(folder.getPath());
        version.setOperationType(operationType);
        version.setCreatedAt(LocalDateTime.now());
        version.setVersionNumber(newVersionNumber);
        version.setBackupPath(backupPath.toString());

        return folderVersionRepository.save(version);
    }

@Override
    public void rollbackToVersion(Long folderId , int versionNumber){

        FolderVersion versioni = folderVersionRepository.findByFolder_IdAndVersionNumber(folderId ,
                versionNumber).orElseThrow(()-> new RuntimeException("Nuk u gjet ky version per kete folder")) ;

        Folder folder = versioni.getFolder();

        switch(versioni.getOperationType()) {
            case "Rename" :
                rollbackRename(folder.getId() , versioni) ;
                break ;
            case "Move" :
                rollbackMove(folder.getId() , versioni) ;
                break ;
            case "Delete" :
                rollbackDelete(folder.getId() , versioni) ;
                break ;
            default:
                throw new IllegalStateException("Vlera e panjohur e operationType: " + versioni.getOperationType());
        }
    }
    @Transactional
    public void rollbackRename(Long folderId , FolderVersion versioni){

        int versionNumber = versioni.getVersionNumber();

        Folder folder = folderRepository.findById(folderId)
                .orElseThrow(() -> new RuntimeException("Folder nuk u gjet me ID: " + folderId));

        if(folder.getStatusi()== Folder.folderStatus.DELETED){
            throw new RuntimeException("Folderi eshte jo aktiv ne databaz nuk behet dot rollback rename") ;
        }
        FolderVersion version = folderVersionRepository.findByFolder_IdAndVersionNumber(folderId, versionNumber)
                .orElseThrow(() -> new RuntimeException("FolderVersion nuk u gjet me version number: " + versionNumber));

        Path pathiPasRename = Paths.get(folder.getPath()).getParent().resolve(version.getFolderName());
        Path pathiIFolderit = Paths.get(folder.getPath().toString()) ;
        if (Files.exists(pathiPasRename)) {
            throw new RuntimeException("Folder rename nuk behet dot sepse ekziston ne ate direktori " +
                    "nje folder me ate emer : " + pathiPasRename) ;
        }
        try {
            Files.move(pathiIFolderit , pathiPasRename , StandardCopyOption.ATOMIC_MOVE) ;

            folder.setFolderName(version.getFolderName());
            folderRepository.save(folder);

            ndryshoPathKurBehetRenameFolderi(pathiIFolderit.toString() , pathiPasRename.toString());
        }catch (IOException e) {
            throw new RuntimeException("File system error gjate rollback rename" + e.getMessage(), e);
        } catch (Exception e) {
            throw new RuntimeException("Error gjate rollback rename  " + e.getMessage(), e);
        }


    }
    @Transactional
    public void rollbackMove(Long folderId , FolderVersion versioni){

        int versionNumber = versioni.getVersionNumber();

        Folder folder = folderRepository.findById(folderId)
                .orElseThrow(() -> new RuntimeException("Folder nuk u gjet me ID: " + folderId));

        if(folder.getStatusi()== Folder.folderStatus.DELETED){
            throw new RuntimeException("Folderi eshte jo aktiv ne databaz nuk behet dot rollback rename") ;
        }
        FolderVersion version = folderVersionRepository.findByFolder_IdAndVersionNumber(folderId, versionNumber)
                .orElseThrow(() -> new RuntimeException("FolderVersion nuk u gjet me version number: " + versionNumber));

        Path pathiPasRename = Paths.get(version.getPath()) ;

        if (!Files.exists(pathiPasRename.getParent())){
            throw  new RuntimeException("Folderi prind i folderit qe po behet move nuk ekziston " +
                    ": " + pathiPasRename.getParent().toString() ) ;
        }
        Path pathiIFolderit = Paths.get(folder.getPath().toString()) ;
        if (Files.exists(pathiPasRename)) {
            throw new RuntimeException("Folder rename nuk behet dot sepse ekziston ne ate direktori " +
                    "nje folder me ate emer : " + pathiPasRename) ;
        }
        try {
            Files.move(pathiIFolderit , pathiPasRename , StandardCopyOption.ATOMIC_MOVE) ;

            folder.setFolderName(version.getFolderName());
            folderRepository.save(folder);

            ndryshoPathKurBehetRenameFolderi(pathiIFolderit.toString() , pathiPasRename.toString());
        }catch (IOException e) {
            throw new RuntimeException("File system error gjate rollback rename" + e.getMessage(), e);
        } catch (Exception e) {
            throw new RuntimeException("Error gjate rollback rename  " + e.getMessage(), e);
        }

    }

    @Transactional
    public void rollbackDelete(Long folderId, FolderVersion folderVersion) {

        int versionNumber = folderVersion.getVersionNumber();

        Folder folder = folderRepository.findById(folderId)
                .orElseThrow(() -> new RuntimeException("Folder nuk u gjet me ID: " + folderId));

        if(folder.getStatusi()== Folder.folderStatus.ACTIVE){
            throw new RuntimeException("Folderi eshte aktiv ne databaz nuk behet dot rollback ") ;
        }
        FolderVersion version = folderVersionRepository.findByFolder_IdAndVersionNumber(folderId, versionNumber)
                .orElseThrow(() -> new RuntimeException("FolderVersion nuk u gjet me version number: " + versionNumber));

        Path originalPath = Paths.get(version.getPath()).normalize(); //ku ishte folderi perpara
        Path backupPath = Paths.get(version.getBackupPath()).normalize() ;//ku eshte ne backup


        //validimet si tek file
        if (!Files.exists(backupPath)) {
            throw new RuntimeException("Backup i folderit nuk ekziston: " + backupPath);
        }

        if (Files.exists(originalPath)) {
            throw new RuntimeException("Pathi ku do rikthehet ekziston: " + originalPath);
        }

        if (!Files.exists(originalPath.getParent())) {
            throw new RuntimeException("Prindi i path-it nuk ekziston: " + originalPath.getParent());
        }

       //te thrras metoden qe rikthen rekursivosht e kam perdoru per ti bere copy ne backup kur fshij nje folder
        try {
            List<Path> restoredPaths =  copyFolderRecursive(backupPath, originalPath);

            // aktivizo folderin ne db
            folder.setStatusi(Folder.folderStatus.ACTIVE);
            folder.setPath(originalPath.toString());
            folderRepository.save(folder);
//per cdo restored path le t ja ndryshoj statusin fileve dhe direktorive
            for (Path p : restoredPaths) {
                String restoredPath = p.toString();


                Folder fo = folderRepository.findByPath(restoredPath.toString()) ;

                if (fo != null && fo.getStatusi() == Folder.folderStatus.DELETED) {
                    fo.setStatusi(Folder.folderStatus.ACTIVE);
                    folderRepository.save(fo);
                }



                fileRepository.findByPath(restoredPath).ifPresent(f -> {
                    f.setStatusi(File.fileStatus.ACTIVE);
                    fileRepository.save(f);
                });
            }

            auditLogService.logAudit("ROLLBACK_FOLDER_DELETE", Map.of(
                    "FolderId", folderId,
                    "RestoredPath", originalPath.toString()
            ));

        } catch (RuntimeException e) {
           //nqs databaza hedh error por krijohet pathi ose folderi , le ta fshij
            try {
                // e kam perdor fshirjen
                if (Files.exists(originalPath)) {
                    Files.walk(originalPath)
                            .sorted(Comparator.reverseOrder())
                            .map(Path::toFile)
                            .forEach(java.io.File::delete);
                }
            } catch (IOException ex) {
                System.err.println("Deshtoi fshirja e folderit te rikthyer: " + ex.getMessage());
            }

            throw new RuntimeException("Gabim gjate rollback", e);
        }


    }

    //nuk i bej dot copy nje folderi me metoden files .copy se leviz vetem direktorine , duhet ti bej traverse direktorive
    //per tju bere copy
    //mund te perdorim fileutils.copydirectory por menyre me e mire dhe me e sigurte keshtu
    //po perdor SimpleFileVisitor se po te rperdor FIleVisitor do implementoj dhe 2 metodat abstrakte
    @Override
    public List<Path> copyFolderRecursive(Path source, Path target) {
        List<Path> restoredPaths = new ArrayList<>();
        try {
//ti ruj pathet qe do kthehen ne menyr qe te bej aktive vetem kto

            //simple visitor i ben extend FileVisitor ku mund te gjejme menyren per fshirjen e folderit , dhe
            //kopjimin e folderit nga source ne target
            Files.walkFileTree(source, new SimpleFileVisitor<>() {
                @Override
                //thirret  cdo here qe gjendet nje direktori e re
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                    Path targetDir = target.resolve(source.relativize(dir));
                    Files.createDirectories(targetDir);
                    restoredPaths.add(targetDir);
                    return FileVisitResult.CONTINUE;
                }

                //thirret per cdo file brenda folderit
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    Path targetFile = target.resolve(source.relativize(file));
                    Files.copy(file, targetFile, StandardCopyOption.REPLACE_EXISTING);
                    restoredPaths.add(targetFile);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            throw new RuntimeException("Error gjate kopjimit te folderit: " + e.getMessage(), e);
        }
//nqs nuk punon ndrysho kto t pathi listen bane void , po i baj commi ngit
        return restoredPaths;
    }

    public void ndryshoPathKurBehetRenameFolderi(String pathiIVjeter , String pathiIRi) {
        try {
            Path fromPrefix = Paths.get(pathiIVjeter).normalize();
            Path toPrefix = Paths.get(pathiIRi).normalize();

            List<Folder> folders = folderRepository.findAllByPathStartingWith(pathiIVjeter);
            for (Folder f : folders) {
                if (f.getStatusi() == Folder.folderStatus.ACTIVE) {
                    Path oldPath = Paths.get(f.getPath()).normalize();
                    if (oldPath.startsWith(fromPrefix)) {
                        //relativize kthen ate qe nuk kan te prebashket 2 pathet
                        Path relative = fromPrefix.relativize(oldPath);
                        Path updatedPath = toPrefix.resolve(relative);
                        f.setPath(updatedPath.toString());
                        folderRepository.save(f);
                    }
                }
            }

            List<File> files = fileRepository.findAllByPathStartingWith(pathiIVjeter);
            for (File f : files) {
                if (f.getStatusi() == File.fileStatus.ACTIVE) {
                    Path oldPath = Paths.get(f.getPath()).normalize();
                    if (oldPath.startsWith(fromPrefix)) {
                        Path relative = fromPrefix.relativize(oldPath);
                        Path updatedPath = toPrefix.resolve(relative);
                        f.setPath(updatedPath.toString());
                        fileRepository.save(f);
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException("Gabim gjate ndryshimit te pathit: " + e.getMessage(), e);
        }
    }
}

