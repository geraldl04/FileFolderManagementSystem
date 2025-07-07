package dev.al.internship.serviceImpl;

import dev.al.internship.entity.File;
import dev.al.internship.entity.FileStorageProperties;
import dev.al.internship.entity.FileVersion;
import dev.al.internship.repository.FileRepository;
import dev.al.internship.repository.FileVersionRepository;
import dev.al.internship.service.AuditLogService;
import dev.al.internship.service.FileVersionService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class FileVersionServiceImpl implements FileVersionService {

    @Autowired
    private FileVersionRepository fileVersionRepository;

    @Autowired
    private FileRepository fileRepository;

    private final FileStorageProperties fileStorageProperties;

    private final AuditLogService auditLogService;

    private static final int MAX_VERSIONS = 5;

    //te ruaj ne file version te dhenat e nje file pra pak a shume si nej file por te ruaj dhe versionin
    //endra tha qe te ruhet deri ne 5 versione , pra ne momentin qe do krijohet nje version i 6 , te bej rearrange
    //version numbers
    @Override
   public  FileVersion createVersion(File file , String operationType){

        List<FileVersion> versionet = fileVersionRepository.findByFile_IdOrderByVersionNumberAsc(file.getId());

        if(versionet.size() >= MAX_VERSIONS) {
            //te marr versionin 1
            FileVersion versioniIpare = versionet.get(0);
            fileVersionRepository.delete(versioniIpare);

        }

//te marr versionin e fundit ne menyre qe kur te shtoj nje tjeter ta incrementoj
        int latestVersion = fileVersionRepository
                .findTopByFile_IdOrderByVersionNumberDesc(file.getId())
                .map(FileVersion::getVersionNumber)
                .orElse(0);

        int newVersionNumber = latestVersion + 1;


        String originalFilename = file.getFilename();
        String extension = "";

        int dotIndex = originalFilename.lastIndexOf('.');
        if (dotIndex != -1) {
            extension = originalFilename.substring(dotIndex);
            originalFilename = originalFilename.substring(0, dotIndex);
        }

        String versionedFilename = originalFilename + "_v" + newVersionNumber + extension;

        Path backupFolder = Paths.get(fileStorageProperties.getBackupPath()).normalize();
        Path backupPath = backupFolder.resolve(versionedFilename);

        FileVersion version = new FileVersion();
        version.setFile(file);
        version.setFilename(file.getFilename());
        version.setPath(file.getPath());
        version.setOperationType(operationType);
        version.setCreatedAt(LocalDateTime.now());
        version.setVersionNumber(newVersionNumber);
        version.setBackupPath(backupPath.toString());

        return fileVersionRepository.save(version);
    }

    public void rollbackToVersion(Long fileId , int versionNumber) {
//marr vesionin qe dua duke perdoru filter kur dua te marr ne nje stream ate qe dua
        FileVersion version = fileVersionRepository.findByFile_IdOrderByVersionNumberDesc(fileId)
                .stream().filter(v -> v.getVersionNumber() == versionNumber)
                .findFirst().orElseThrow(() -> new RuntimeException("Versioni nuk u gjet "));

        File file = version.getFile() ;

        switch (version.getOperationType()) {
            case "Rename":
                rollbackRename(file.getId(), version);
                break;
            case "Move":
                rollbackMove(file.getId(), version);
                break;
            case "Delete":
                 rollbackDeletedFile(file.getId(), version);
                break;
            default:
                throw new IllegalStateException("Vlera e panjohur e operationType: " + version.getOperationType());
        }

    }
    public void rollbackRename(Long fileId, FileVersion version) {
//te tentoj te marr file qe do i bej rollback
        File file = fileRepository.findById(fileId)
                .orElseThrow(() -> new RuntimeException("File nuk u gjet me ID: " + fileId));
//nqs statusin e ka deleted sa vlere rename
        if (file.getStatusi() == File.fileStatus.DELETED) {
            throw new RuntimeException("File i fshire nuk mund ti behet rename.");
        }
//te marr pathin qe ka ky file tani dhe filename nga versioni dhe pathi i ri do jete pathi i tanishem me newName
        Path currentPath = Paths.get(file.getPath()).normalize();
        String oldFilename = Paths.get(version.getPath()).getFileName().toString();

        Path newPath = currentPath.getParent().resolve(oldFilename);

        if (!Files.exists(currentPath)) {
            throw new RuntimeException("File nuk ekziston ne disk: " + currentPath);
        }

        if (Files.exists(newPath)) {
            throw new RuntimeException("Ekziston nje file me emrin e ri qe do vendosesh " + newPath);
        }

        try {
            Files.move(currentPath, newPath);

            file.setPath(newPath.toString());
            file.setFilename(oldFilename);
            fileRepository.save(file);

            auditLogService.logAudit("ROLLBACK_RENAME", Map.of(
                    "FileId", fileId,
                    "OldFilename", currentPath.getFileName().toString(),
                    "NewFilename", oldFilename
            ));

        } catch (IOException e) {
            throw new RuntimeException("Gabim gjate rename rollback: " + e.getMessage());
        }
    }

    public void rollbackMove(Long fileId, FileVersion version) {

        File file = fileRepository.findById(fileId)
                .orElseThrow(() -> new RuntimeException("File nuk u gjet me ID: " + fileId));

        if (file.getStatusi() == File.fileStatus.DELETED) {
            throw new RuntimeException("File i fshire nuk mund te levizet.");
        }
        //pathi i filet qe do bej move
        Path currentPath = Paths.get(file.getPath()).normalize();
//direktoria ku do i bej move marre nga versioni
        Path rollbackDir = Paths.get(version.getPath()).getParent();
        //ti bej resolve sipas filename qe te marr pozitcionin e sakte , pasi emri mund ti kete ndryshuar
        //qe nga momenti qe eshte bere move e me vone psh nese i bej move me emrin gerald , i bej rename ja bej
        //geraldoooo , kur ti bej move e dua me emrin geraldoooo jo gerald prandaj
        Path targetPath = rollbackDir.resolve(file.getFilename());

        if (!Files.exists(currentPath)) {
            throw new RuntimeException("File nuk ekziston ne disk: " + currentPath);
        }
//nqss nuk ekzisto folderi prind i filet nuk i ben dot move
        if (rollbackDir == null || !Files.exists(rollbackDir)) {
            throw new RuntimeException("Folderi target nuk ekziston: " + rollbackDir);
        }
//nqs ekzisto nje file aty ku do bejme move ska logjike
        if (Files.exists(targetPath)) {
            throw new RuntimeException("Nje file me te njejtin emer ekziston ne destinacion: " + targetPath);
        }

        try {
            Files.move(currentPath, targetPath);

            file.setPath(targetPath.toString());
            fileRepository.save(file);

            auditLogService.logAudit("ROLLBACK_MOVE", Map.of(
                    "FileId", fileId,
                    "OldPath", currentPath.toString(),
                    "NewPath", targetPath.toString()
            ));

        } catch (IOException e) {
            throw new RuntimeException("Gabim gjate move rollback: " + e.getMessage());
        }
    }

    public void rollbackDeletedFile(Long fileId, FileVersion version) {

        File file = fileRepository.findById(fileId)
                .orElseThrow(() -> new RuntimeException("File nuk u gjet me ID ne databaze: " + fileId));

//        if (file.getStatusi() == File.fileStatus.DELETED) {
//            throw new RuntimeException("File i fshire nuk mund ti behet rename.");
//        }
        Path pathiParaFshirjes = Paths.get(version.getPath()).normalize();
        Path pathiIFiletNeFolderinBackup = Paths.get(version.getBackupPath()).normalize();
        if (!Files.exists(pathiIFiletNeFolderinBackup)) {
            throw new RuntimeException("File nuk u gjet ne backup  me ID: " + fileId);
        }

        if(Files.exists(pathiParaFshirjes)){
            throw new RuntimeException(" Pathi ku do rikthehet ekziston " + pathiParaFshirjes);
        }
        if(!Files.exists(pathiParaFshirjes.getParent())){
            throw new RuntimeException("Folderi ku do rikthehet eshte fshire dhe nuk ekziston "
                    + pathiParaFshirjes.getParent());
        }
        if (Files.isDirectory(pathiIFiletNeFolderinBackup)) {
            throw new RuntimeException("Backup file nuk eshte nje file: " + pathiIFiletNeFolderinBackup);
        }

        try {
            Files.copy(pathiIFiletNeFolderinBackup ,
                    pathiParaFshirjes) ;

            file.setStatusi(File.fileStatus.ACTIVE);
            file.setFilename(pathiParaFshirjes.getFileName().toString());
            file.setPath(pathiParaFshirjes.toString());


            fileRepository.save(file);

            auditLogService.logAudit("ROLLBACK_DELETE", Map.of(
                    "FileId", fileId,
                    "RestoredPath", pathiParaFshirjes.toString()
            ));
        } catch (RuntimeException | IOException e ) {

            try {
                Files.deleteIfExists(pathiParaFshirjes);
            } catch (IOException ex) {

                System.err.println("Deshtoi fshirja e filet te rikthyer " + ex.getMessage());
            }
            throw new RuntimeException("Gabim gjate delete rollback: " + e.getMessage());

        }


    }




}
