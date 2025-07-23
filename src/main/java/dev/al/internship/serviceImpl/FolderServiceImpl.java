package dev.al.internship.serviceImpl;

import dev.al.internship.dtos.FileDto;
import dev.al.internship.dtos.FolderDto;
import dev.al.internship.entity.*;
import dev.al.internship.repository.FileRepository;
import dev.al.internship.repository.FolderRepository;
import dev.al.internship.repository.FolderVersionRepository;
import dev.al.internship.security.SecurityUtil;
import dev.al.internship.service.*;
import jakarta.annotation.PostConstruct;
import jakarta.transaction.Transactional;
import org.springframework.security.access.AccessDeniedException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDateTime;
import java.util.*;


@Service
@RequiredArgsConstructor
public class FolderServiceImpl implements FolderService {

    @Autowired
    private FileStorageProperties fileStorageProperties;

    @Autowired
    private final AuditLogService auditLogService;


    @Autowired
    private ZipService zipService;
    @Autowired
    private FolderRepository folderRepository;

    @Autowired
    private FolderVersionRepository folderVersionRepository;


    @Autowired
    private FolderVersionService folderVersionService;

    @Autowired
    private FileRepository fileRepository;


    private Path baseDir;

    @Autowired
    private PermissionServiceImpl permissionService;

    @PostConstruct
    public void init() {
        this.baseDir = Paths.get(fileStorageProperties.getRootPath()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(baseDir);
        } catch (IOException e) {
            throw new RuntimeException("Nuk u krijua dot direktoria", e);
        }
    }

    @Override
    @Transactional
    //mund te perdorim trsnactional qe siguron rollback ne db nqs it fails manaxhon vetem databazen
    //menaxhimin e  filet ne rast te ndonje gabimi duhet me e fshi vete
    public Folder createFolder(String path) {
//logjika njesoj me filet
        try {
            Path folderPath = baseDir.resolve(path).normalize();


            //String folderName  = folderPath.getFileName().toString()   ;

            // Kontrollo qe folderPath te jete ne brendesi te baseDir
            if (!folderPath.startsWith(baseDir)) {
                throw new AppException("Folderi jashte direktorise baze");
            }
//pasi psh ne desktop ka file qe nuk ekzisotjne ne db por ekzistojne ne direktori
//            Folder existingFolder = folderRepository.findByPath(folderPath.toString());
//
//            if (existingFolder != null) {
//                throw new RuntimeException("Folderi ekziston ne DB ");
//            }

            if (Files.exists(folderPath)) {
                throw new AppException("Folderi ekziston ne ate path");
            }

            Optional<Folder> existingFolderOpt = folderRepository.findByFolderNameAndPath
                    (folderPath.getFileName().toString(), folderPath.toString());

            if (existingFolderOpt.isPresent()) {
                Folder folderiEkzistus = existingFolderOpt.get();
                assignCurrentUserToFolder(folderiEkzistus);

                if (folderiEkzistus.getStatusi() == Folder.folderStatus.ACTIVE) {
                    throw new AppException("Folderi ekziston ne ate path, ne databaze dhe eshte aktiv");
                } else {

                    Files.createDirectories(folderPath);
                    folderiEkzistus.setStatusi(Folder.folderStatus.ACTIVE);
                    folderRepository.save(folderiEkzistus);
                    return folderiEkzistus;
                }
            } else {
                Files.createDirectories(folderPath);

//get filename do jete pjesa me e larget e pathit pra e fundit
                Folder folder = new Folder();
                assignCurrentUserToFolder(folder);
                folder.setFolderName(folderPath.getFileName().toString());
                folder.setPath(folderPath.toString());
                folder.setCreatedAt(LocalDateTime.now());

                Folder savedFolder = folderRepository.save(folder);

                auditLogService.logAudit("CreateFolder_Sukses", Map.of(
                        "Path", folderPath.toString(),
                        "FolderName", folder.getFolderName()
                ));

                return savedFolder;
            }

        } catch (IOException e) {
            auditLogService.logAudit("CreateFolder_Deshtoi", Map.of(
                    "Path", path,
                    "Error", e.getMessage()
            ));
            throw new AppException("Nuk u krijua folderi: " + e.getMessage());
        }
    }

@Transactional
    @Override
    public Folder renameFolder(String path, String newName) {
        try {


            validateFolderName(newName);

            //eshte perdorur resolve sibling the i ben resolve ne baze te pathit prind , pra zevenson el e fundit te pathit me new name
            //psh nese kemi current path test/test2 new folder do jete test/newName
            Path currentFolderPath = baseDir.resolve(path).normalize();

            Folder folder = folderRepository.findByPath(currentFolderPath.toString());

            validateFolderAccess(folder);

            Path newFolderPath = currentFolderPath.resolveSibling(newName);


            if (!Files.exists(currentFolderPath)) {

                throw new AppException("Folder qe do behet " +
                        "rename nuk ekziston" + currentFolderPath, "FOLDER_NOT_FOUND", 404);
            }
            if(Files.exists(newFolderPath) ) {

                throw new AppException("Pathi i folderit te ri ekziston" + newFolderPath, "FOLDER_ALREADY_EXISTS", 409);
            }
            if(currentFolderPath.equals(newFolderPath)) {

                throw new AppException("Po tenton te besh rename me te njejtin emer" +
                        " " + newFolderPath, "FOLDER_SAME_NAME", 400);
            }
            //atomic move do thote qe nese move eshte i suskesshem si funksion  , folderi do jete ne lokationin e ri
            //perndryshe nese move deshton , asgje nuk do ndryshoje , shmang partial move


            if (folder==null ||  (folder.getStatusi() == Folder.folderStatus.DELETED) ){
                throw new AppException("Folder eshte i fshire nuk behet dot rename ", "FOLDER_DELETED", 400);
            }

            FolderVersion version = folderVersionService.createVersion(folder, "Rename");

            Files.move(currentFolderPath, newFolderPath , StandardCopyOption.ATOMIC_MOVE);
//kur i bej rename nje folderi duhet ti bej rename pathit te nendirektoriev dhe fileve
            String pathiIVjeter = currentFolderPath.toString();
            String pathiIRi = newFolderPath.toString();

            ndryshoPathKurBehetRenameFolderi(pathiIVjeter , pathiIRi) ;


            folder.setFolderName((newName));
            folder.setPath(newFolderPath.toString());

            Folder savedFolder = folderRepository.save(folder);

            auditLogService.logAudit("RenameFolder_Sukses", Map.of(
                    "Pathi vjeter", currentFolderPath.toString(),
                    "Pathi i ri", newFolderPath.toString(),
                    "Emri i ri", newName
            ));

            return savedFolder;

        }catch (RuntimeException | IOException e ) {
            e.printStackTrace();
            throw new RuntimeException("Nuk u be rename folderi: " + e.getMessage());
        }
    }

@Override
@Transactional
public void deleteFolder(String pathh) {
    try {
        Path currentFolderPath = baseDir.resolve(pathh).normalize();

        Folder folder = folderRepository.findByPathAndStatusi(currentFolderPath.toString() , Folder.folderStatus.ACTIVE).orElseThrow();
        validateFolderAccess(folder);

        if (!Files.exists(currentFolderPath)) {
            throw new AppException(
                    "Folder to delete does not exist: " + currentFolderPath,
                    "FOLDER_NOT_FOUND",
                    404
            );
        }

        Folder rootFolder = findActiveRootFolder(currentFolderPath);

        deleteAlreadyDeletedSubfolders(currentFolderPath);

        markAllChildrenAsDeleted(currentFolderPath);

        Path backupPath = backupFolderBeforeDeletion(currentFolderPath, rootFolder);

        deleteFromDisk(currentFolderPath);
        markRootAsDeleted(rootFolder);

        auditLogService.logAudit("DeleteFolder_Sukses",
                Map.of("Path", currentFolderPath.toString()));

    } catch (IOException e) {
        throw new AppException(
                "Failed to delete folder: " + e.getMessage(),
                "IO_EXCEPTION",
                500
        );
    }
}

    @Override
    public Folder moveFolder(String currentPath, String destinationPath) {
        try {
//e njejte si te file
            Path source = baseDir.resolve(currentPath).normalize();
            Folder folder = folderRepository.findByPath(source.toString());

            validateFolderAccess(folder);
            Path destination = baseDir.resolve(destinationPath).normalize() ;

            if (!Files.exists(source) ) {
                auditLogService.logAudit("MoveFolder_BurimiNukEkziston", Map.of("Source", source.toString()));
                throw new AppException("Burimi nuk ekziston: " + source, "MOVE_FOLDER_SOURCE_NOT_FOUND", 404);
            }
            if (!Files.isDirectory(source)) {
//                auditLogService.logAudit("MoveFolder_BurimiNukEshtFolder", Map.of("Source", source.toString()));
                throw new AppException("Burimi nuk eshte folder: " + source, "MOVE_FOLDER_SOURCE_NOT_DIRECTORY", 400);
            }

            if (!Files.exists(destination) ) {
                throw new AppException("Folderi destinacion nuk ekziston: " + destination, "MOVE_FOLDER_DESTINATION_NOT_FOUND", 404);
            }
            if ( !Files.isDirectory(destination)) {

                throw new AppException("Folderi destinacion nuk eshte" +
                        " direktori: " + destination, "MOVE_FOLDER_DESTINATION_NOT_DIRECTORY", 400);
            }

            Path finalDestination = destination.resolve(source.getFileName());

            if (Files.exists(finalDestination)) {

                throw new RuntimeException("Folderi  me ket destinacion (emer) ekziston " + finalDestination);
            }



            if (folder == null ||  (folder.getStatusi() == Folder.folderStatus.DELETED) ) {
                auditLogService.logAudit("MoveFolder_FolderNukU GjetNeDB", Map.of("Source", source.toString()));
                throw new RuntimeException("Folder nuk u gjet ne DB  " + source);
            }

            FolderVersion version = folderVersionService.createVersion(folder, "Move");

            Files.move(source, finalDestination, StandardCopyOption.REPLACE_EXISTING);

            String pathiIVjeter = source.toString();
            String pathiIRi = finalDestination.toString();

            ndryshoPathKurBehetRenameFolderi(pathiIVjeter , pathiIRi) ;

            folder.setPath(finalDestination.toString());
            folder.setFolderName(finalDestination.getFileName().toString());

            Folder savedFolder = folderRepository.save(folder);

            auditLogService.logAudit("MoveFolder_Sukses", Map.of(
                    "Pathi vjeter", source.toString(),
                    "Pathi i ri", finalDestination.toString()
            ));

            return savedFolder;

    }catch (IOException e) {
            auditLogService.logAudit("MoveFolder_Deshtoi", Map.of(
                    "Burimi", currentPath,
                    "Destinacioni", destinationPath,
                    "Error", e.getMessage()
            ));
            throw new AppException("Nuk u zhvendos dot folderi: " + e.getMessage(),
                    "MOVE_FOLDER_IO_ERROR", 500);
    }

}

 @Override
 public List<FolderDto> getFolders(Long folderId){

     Folder folder = folderRepository.findById(folderId)
             .orElseThrow(() -> new RuntimeException("Folder nuk u gjet me ID: " + folderId));

     List<FolderDto> lista = new ArrayList<FolderDto>();
     if(folder.getStatusi()== Folder.folderStatus.DELETED){
         throw new RuntimeException("Folderi eshte fshire ne databaz dhe ne disk ") ;
     }

     Path pathFolder = Paths.get(folder.getPath().toString()).normalize();

     try {
         Files.walkFileTree(pathFolder, new SimpleFileVisitor<>() {
             @Override
             //thirret  cdo here qe gjendet nje direktori e re
             public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                 FolderDto dto = new FolderDto();
                 dto.setFolderPath(dir.toString());
                 dto.setFolderName(dir.getFileName().toString());

                 lista.add(dto);
                 return FileVisitResult.CONTINUE;
             }
         });
     } catch (IOException e) {
         throw new RuntimeException(e);
     } return lista ;
 }

@Override
    public List<FileDto> getFiles(Long folderId){

        Folder folder = folderRepository.findById(folderId)
                .orElseThrow(() -> new RuntimeException("Folder nuk u gjet me ID: " + folderId));

        List<FileDto> lista = new ArrayList<FileDto>();

        if(folder.getStatusi()== Folder.folderStatus.DELETED){
            throw new RuntimeException("Folderi eshte fshire ne databaz dhe ne disk ") ;
        }

        Path pathFolder = Paths.get(folder.getPath().toString()).normalize();

        try {
            Files.walkFileTree(pathFolder, new SimpleFileVisitor<>() {
                @Override
                //thirret  cdo here qe gjendet nje direktori e re
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                    return FileVisitResult.CONTINUE;
                }

                //thirret per cdo file brenda folderit
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                   FileDto dto = new FileDto();
                   dto.setFilePath(file.toString());
                   dto.setFileName(file.getFileName().toString());
                   lista.add(dto);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            throw new RuntimeException(e);
        } return lista ;
    }

//mund te duhet qe te ruaj nje nje folder zip ne db te shikoj si mund te jete me e mira
    //un e kam bere qe kur te kthehet ne zip te ruhet si file
    @Override
    public void ktheFolderNeZip(String sourceDirPath) {
     //te marr burimin duke i bere normalize
        Path sourcePath = baseDir.resolve(sourceDirPath).normalize();

        Folder folder = folderRepository.findByPath(sourcePath.toString());
        validateFolderAccess(folder);

        if (!Files.exists(sourcePath) || !Files.isDirectory(sourcePath)) {
            throw new RuntimeException("Direktoria burim nuk ekz ose nuk eshte dir" + sourcePath);
        }
        //te marr dest
        String zipFileName = sourcePath.getFileName().toString() + ".zip";

        Path zipPath = baseDir.resolve(zipFileName).normalize();

        if (Files.exists(zipPath)) {
            throw new RuntimeException("Ky zip file ekziston ne kete path " + zipPath);
        }
        //therras metoden .
        zipService.zipDirectory(sourcePath.toString(), zipPath.toString());


        //si te logjika e upload meqe po perdor status active
        Optional<File> existingFileOpt = fileRepository
                .findByFilenameAndPath(zipFileName, zipPath.toString());
//nqs ky zip ka ekzistuar me perpara me te njejten filename dhe path mos e shto si row te ri
        //por ndryshoja statusin na deleted ne aktiv dhe beje setZip true qe te identifikohet si zip
        if (existingFileOpt.isPresent()) {
            File existingFile = existingFileOpt.get();
            if (existingFile.getStatusi() == File.fileStatus.DELETED) {

                existingFile.setStatusi(File.fileStatus.ACTIVE);
                existingFile.setSize(zipPath.toFile().length());
                existingFile.setCreatedAt(LocalDateTime.now());
                existingFile.setZip(true);
                existingFile.setCreatedBy(SecurityUtil.getCurrentUser());
                fileRepository.save(existingFile);
            } else {
                throw new RuntimeException("Zip file ekziston tashme ne kete path: " + zipPath);
            }
        } else {
//perndryshe nese ska ekzistuar krijoje te ri
            File file = new File();
            file.setZip(true);
            file.setFilename(zipFileName);
            file.setSize(zipPath.toFile().length());
            file.setStatusi(File.fileStatus.ACTIVE);
            file.setPath(zipPath.toString());
            file.setCreatedBy(SecurityUtil.getCurrentUser());
            fileRepository.save(file);
        }

        auditLogService.logAudit("ZipFolder_Sukses", Map.of(
                "SourceDir", sourcePath.toString(),
                "ZipFilePath", zipPath.toString()
        ));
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

    private Folder findActiveRootFolder(Path path) {
        return folderRepository.findByPathAndStatusi(path.toString(), Folder.folderStatus.ACTIVE)
                .orElseThrow(() -> new RuntimeException("Nuk u gjet folder aktiv per ket path"));
    }

    private void deleteAlreadyDeletedSubfolders(Path currentFolderPath) {
        List<Folder> deletedSubfolders = folderRepository
                .findAllByPathStartingWithAndStatusi(currentFolderPath.toString(), Folder.folderStatus.DELETED);

        for (Folder deletedFolder : deletedSubfolders) {
            List<FolderVersion> versions = folderVersionRepository.findByFolder_IdOrderByVersionNumberDesc(deletedFolder.getId());
            for (FolderVersion version : versions) {
                Path backupPath = Paths.get(version.getBackupPath()).normalize();
                try {
                    if (Files.exists(backupPath)) {
                        Files.walk(backupPath)
                                .sorted(Comparator.reverseOrder())
                                .map(Path::toFile)
                                .forEach(java.io.File::delete);
                    }
                } catch (IOException e) {
                    System.err.println("Deshtoi fshirja e backup folderit: " + backupPath + " -> " + e.getMessage());
                }
            }
            folderVersionRepository.deleteByFolderId(deletedFolder.getId());
            folderRepository.delete(deletedFolder);
        }
    }

    private void markAllChildrenAsDeleted(Path currentFolderPath) throws IOException {
        Files.walk(currentFolderPath)
                .sorted(Comparator.reverseOrder())
                .forEach(path -> {
                    try {
                        if (Files.isDirectory(path)) {
                            Folder folder = folderRepository.findByPathAndStatusi(path.toString(), Folder.folderStatus.ACTIVE)
                                    .orElseThrow(() -> new RuntimeException("Nuk u gjet folder aktiv per kete path qe te behet deleted"));
                            folder.setStatusi(Folder.folderStatus.DELETED);
                            folderRepository.save(folder);
                        } else {
                            File file = fileRepository.findByPathAndStatusi(path.toString(), File.fileStatus.ACTIVE)
                                    .orElseThrow(() -> new RuntimeException("File aktiv nuk u gjet ne databaze per pathin: " + path));
                            file.setStatusi(File.fileStatus.DELETED);
                            fileRepository.save(file);
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                        throw new RuntimeException("Gabim gjate ndrrimit te statusit ne delete ne funksionin delete folder per pathin " + path + " -> " + e.getMessage());
                    }
                });
    }

    private Path backupFolderBeforeDeletion(Path currentFolderPath, Folder rootFolder) {
        Path backupTarget = Paths.get(fileStorageProperties.getBackupPath());

        FolderVersion version = folderVersionService.createVersion(rootFolder, "Delete");

        String originalFilename = currentFolderPath.getFileName().toString();
        String extension = "";

        int dotIndex = originalFilename.lastIndexOf(".");
        if (dotIndex != -1) {
            extension = originalFilename.substring(dotIndex);
            originalFilename = originalFilename.substring(0, dotIndex);
        }

        String versionedBackupFilename = originalFilename + "_v" + version.getVersionNumber() + extension;
        Path backupFilePath = backupTarget.resolve(versionedBackupFilename).normalize();

        folderVersionService.copyFolderRecursive(currentFolderPath, backupFilePath);

        return backupFilePath;
    }

    private void deleteFromDisk(Path folderPath) throws IOException {
        Files.walk(folderPath)
                .sorted(Comparator.reverseOrder())
                .map(Path::toFile)
                .forEach(java.io.File::delete);
    }

    private void markRootAsDeleted(Folder rootFolder) {
        rootFolder.setStatusi(Folder.folderStatus.DELETED);
        folderRepository.save(rootFolder);
    }

    private void validateFolderName(String folderName) {

        String allowedPattern = "^[a-zA-Z0-9._-]+$";
        int maxLength = 255;

        if (folderName == null || folderName.isBlank()) {
            throw new AppException("Emri i folderit nuk mund te jete bosh");
        }

        if (folderName.length() > maxLength) {
            throw new AppException("Emri i folderit eshte shume i gjate Maksimumi: " + maxLength + " karaktere");
        }

        if (!folderName.matches(allowedPattern)) {
            throw new AppException("Emri i folderit permban karaktere forbidden. Lejohen vetem shkronja, numra, pika etj");
        }
    }
    private void validateFolderAccess(Folder folder) {
        User currentUser = SecurityUtil.getCurrentUser();

        if (currentUser == null) {
            throw new AccessDeniedException("User jo i autentikuar");
        }

        boolean isOwner = folder.getCreatedBy() != null && folder.getCreatedBy().getId().equals(currentUser.getId());
        boolean isAdmin = SecurityUtil.isCurrentUserAdmin();
        boolean hasPermission = permissionService.hasAccess(currentUser, folder.getId(), "folder");

        if (!isOwner && !isAdmin && !hasPermission) {
            throw new AccessDeniedException("Nuk ke akses ne kete folder");
        }
    }

    private void assignCurrentUserToFolder(Folder folder) {
        User currentUser = SecurityUtil.getCurrentUser();

        if (currentUser == null) {
            throw new AccessDeniedException("User  te jet i aut per te krijuaar nje file ");
        }

        folder.setCreatedBy(currentUser);
    }

}
