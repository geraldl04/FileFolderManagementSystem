package dev.al.internship.serviceImpl;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.al.internship.dtos.FolderDto;
import dev.al.internship.entity.*;
import dev.al.internship.repository.FileRepository;
import dev.al.internship.repository.FileVersionRepository;
import dev.al.internship.repository.FolderRepository;
import dev.al.internship.service.AuditLogService;
import dev.al.internship.service.EmailService;
import dev.al.internship.service.FileService;
import dev.al.internship.service.FileVersionService;
import jakarta.annotation.PostConstruct;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDateTime;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;


@Service
@RequiredArgsConstructor //gjeneron per fushat finale
public class FileServiceImpl implements FileService {

    private final FileRepository fileRepository;
    private final FileStorageProperties fileStorageProperties;
    private final AuditLogService auditLogService;

    @Autowired
    private EmailService emailService;

    @Autowired
    private FolderRepository folderRepository;


    private final FileVersionRepository fileVersionRepository;

    private Path baseDir;

    private Path backupPath ;

    //ne formatet json perdoret ObjectMapper per te serializuar responses , dhe deserialize requests
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private FileVersionService fileVersionService;

    //perdoret per ti bere mark nje metode dhe i thot spring qe ekzekutoje kete metod pasi ke bere dependency
    //injection por para se klasa te perdoret si service , mund te perdoret vetem nje metode e tille per klase
    //duhet te ktheje void , pa parametra
    @PostConstruct
    public void init() {
        this.baseDir = Paths.get(fileStorageProperties.getRootPath()).toAbsolutePath().normalize();
        this.backupPath = Paths.get(fileStorageProperties.getBackupPath()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(backupPath) ;
            Files.createDirectories(baseDir);
        } catch (IOException e) {
            throw new RuntimeException("Nuk u krijua dot direktoria", e);
        }


    }

    //ideja eshte qe per backupp te ruaj ne nje direktori brenda basedir per momentin qe te mbaj te dhenat e
    //fileve para ndryshimit


    @Override
    public File saveFile(File file) {
        return fileRepository.save(file);
    }

//ta bej atomic nese deshton databaza te mos behet upload ne direktori
    @Override
    @Transactional
    public File uploadFile(MultipartFile multipartFile) {
        //te provoj te marr filename duke perdorur met e gatshme te multipartfile interface

        String fileName = multipartFile.getOriginalFilename();

        if (fileName == null || fileName.isEmpty()) {
            throw new RuntimeException("File i gabuar");
        }

        Path targetPath = this.baseDir.resolve(fileName).normalize(); //pathi ku do ruhet file ne disk

        if (!targetPath.startsWith(baseDir)) {
            throw new RuntimeException("Path jashte direktorise baze");
        }
        try {
            //resolve kthen pathin qe ka qene der ne ato momente duke i shtuar percaktimi
            //nga resolve qe ne kete rast filename pra C/user/user/desktop/files + /emriFiletQeBehetUpload
            if (Files.exists(targetPath)) {
                throw new RuntimeException("Ky file ekziston ne kete direktori  ");
            }

            //duke qene se eshte unik ne baze te filename dhe path
            Optional<File> existingFileOpt = fileRepository.findByFilenameAndPath(fileName, targetPath.toString());

            if (existingFileOpt.isPresent()) {
                File existingFile = existingFileOpt.get();

                if (existingFile.getStatusi() == File.fileStatus.ACTIVE) {

                    throw new RuntimeException("Ky file eshtee aktiv ne db ");
                }
                try (InputStream inputStream = multipartFile.getInputStream()) {
                    Files.copy(inputStream, targetPath, StandardCopyOption.REPLACE_EXISTING);
                }

                existingFile.setStatusi(File.fileStatus.ACTIVE);
                existingFile.setSize(multipartFile.getSize());
                existingFile.setType(multipartFile.getContentType());

                auditLogService.logAudit("Upload_File_Success", Map.of(
                        "Filename", fileName,
                        "ContentType", multipartFile.getContentType(),
                        "Size", multipartFile.getSize(),
                        "Path", targetPath.toString()
                ));

                if (fileName.toLowerCase().endsWith(".zip")) {
                    existingFile.setZip(true);
                    // unzipAndSave(targetPath);
                }
                return fileRepository.save(existingFile);

        }try (InputStream inputStream = multipartFile.getInputStream()) {
                Files.copy(inputStream, targetPath);
            }
                //kopjo kontentin e file qe do behet upload ne target Directory , nqs ekzisto nje file me te njejtin emer
                //beji overwrite
                auditLogService.logAudit("Upload_File_Success", Map.of(
                        "Filename", fileName,
                        "ContentType", multipartFile.getContentType(),
                        "Size", multipartFile.getSize(),
                        "Path", targetPath.toString()
                ));

                File file = new File();
                file.setFilename(fileName);
                file.setPath(targetPath.toString());
                file.setSize(multipartFile.getSize());
                file.setType(multipartFile.getContentType());
//nqs eshte e tipit zip le t bej unzip
            if (fileName.toLowerCase().endsWith(".zip")) {
                file.setZip(true);
               // unzipAndSave(targetPath);
            }

                return fileRepository.save(file);



        } catch (IOException  e) {

            try {
                if (Files.exists(targetPath)) {
                    Files.delete(targetPath);
                }
            } catch (IOException cleanup) {
                auditLogService.logAudit("Cleanup_Failure", Map.of(
                        "Filename", fileName,
                        "Error", cleanup.getMessage()
                ));
            }
            auditLogService.logAudit("Upload_File_Failure", Map.of(
                    "Filename", multipartFile.getOriginalFilename(),
                    "Error", e.getMessage()
            ));
            throw new RuntimeException("Nuk u be dot upload file .  Error: " + e.getMessage());
        }
    }


    //kte uploadin e dyte po e marr si path relativ , pra do behet upload brenda direktorise se madhe qe e kemi percak si base dir
    //por se ku e caktojm vete , idea eshte njesoj me uploadin e pare

    @Override
    @Transactional
    public File uploadFileToPath(MultipartFile multipartFile, String pathiRelativ) {
        String fileName = multipartFile.getOriginalFilename();
        if (fileName == null || fileName.isEmpty()) {
            throw new RuntimeException("File i gabuar");
        }

        //per te ndaluar kalimin ne direktori te tjera
        if (pathiRelativ.contains("..") || pathiRelativ.contains(":/") ||
                pathiRelativ.contains("\\") || pathiRelativ.startsWith("/")) {
            throw new RuntimeException("Permban karak te ndaluara");
        }

        //te marr pathin dhe nqs nuk ekzisto mos ta krijoj si direktori  , me pas ti bej resolve sipas emrit te filet qe ti bej copy
        Path destinationDir = this.baseDir.resolve(pathiRelativ).normalize();

        if (!destinationDir.startsWith(this.baseDir)) {
            throw new RuntimeException("Pathi eshte jashte direktorise ");
        }

        if (!Files.exists(destinationDir)) {
            throw new RuntimeException("Folderi nuk ekziston ");
        }

        Path targetDir = destinationDir.resolve(fileName);

        boolean ekzistonNeDisk = false ;

        if(Files.exists(targetDir)) {
            throw new RuntimeException("File me te njejtin emer ndodhet ne direktori ");
        }
        try {

            // e njejta logjike nese gjendet ui njejti filename dhe filepath ne db beja statusin aktiv
            Optional<File> existingFileOpt = fileRepository.findByPath(targetDir.toString());
            if (existingFileOpt .isPresent() ) {
                File existingFile = existingFileOpt.get();

                Files.copy(multipartFile.getInputStream(), targetDir, StandardCopyOption.REPLACE_EXISTING);

                ekzistonNeDisk = true ;

                existingFile.setStatusi(File.fileStatus.ACTIVE);
                existingFile.setSize(multipartFile.getSize());
                existingFile.setType(multipartFile.getContentType());
                existingFile.setPath(targetDir.toString());

                auditLogService.logAudit("UploadFileToPath_Update_Success", Map.of(
                        "Filename", fileName,
                        "ContentType", multipartFile.getContentType(),
                        "Size", multipartFile.getSize(),
                        "Path", targetDir.toString()
                ));
//nqs eshte e tipit zip le ta bej setZip true
                if (fileName.toLowerCase().endsWith(".zip")) {
                    existingFile.setZip(true);
                    // unzipAndSave(targetPath);
                }

                return fileRepository.save(existingFile);
            }
            if (Files.exists(targetDir)) {
                throw new RuntimeException("File me te njejtin emer ndodhet ne direktori");
            }
            Files.copy(multipartFile.getInputStream(), targetDir, StandardCopyOption.REPLACE_EXISTING);

            ekzistonNeDisk = true ;
            auditLogService.logAudit("UploadFileToPath_Success", Map.of(
                    "Filename", fileName,
                    "ContentType", multipartFile.getContentType(),
                    "Size", multipartFile.getSize(),
                    "Path", targetDir.toString()
            ));

            File file = new File();
            file.setFilename(fileName);
            file.setPath(targetDir.toString());
            file.setSize(multipartFile.getSize());
            file.setType(multipartFile.getContentType());

            //nqs eshte e tipit zip le t bej unzip
            if (fileName.toLowerCase().endsWith(".zip")) {
                file.setZip(true);
                // unzipAndSave(targetPath);
            }
            return fileRepository.save(file);

        } catch (IOException | RuntimeException e) {
//nqs per ndonje arsye krijohet si dir por db hedh nje exception , fshije dir e krijuar
            if(ekzistonNeDisk && Files.exists(targetDir)) {

                try {
                    Files.delete(targetDir);
                } catch (IOException fshirjeAtomic) {

                    auditLogService.logAudit("Cleanup_Failure", Map.of(
                            "Filename", fileName,
                            "Error", fshirjeAtomic.getMessage() ));
                }
            }
            auditLogService.logAudit("Upload_File_Failure", Map.of(
                    "Filename", multipartFile.getOriginalFilename(),
                    "Error", e.getMessage()
            ));
            throw new RuntimeException("Nuk u be dot upload file .  Error: " + e.getMessage());
        }

    }



    //pyetje per endren . ketu download behet nga direktoria e gatshme dhe thjesht e kthej ate qe kexoj
//idea ne app esht qe ka nje file appi dua ta shkarkoj ate ne nje direktori
    @Override
    public byte[] downloadFile(Long id) {

        //te marr filen dhe pathin ne baze te id
        File file = fileRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("File me id " + id + " nuk u gjet"));


        Path filePath = Paths.get(file.getPath()).normalize();

        CustomUserDetails user = (CustomUserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
//.normalize perdoret nqs ka .. . per te treguar direktorine dhe prindin e saj , normalize i eliminon ato
        try {

            if (file.getStatusi() == File.fileStatus.DELETED) {
                throw new RuntimeException("File me id " + id + " eshte fshire");
            }

            if (!Files.exists(filePath)) {
                throw new RuntimeException("File nuk ekziston ne disk: " + filePath);
            }

            byte [] fileContent = Files.readAllBytes(filePath);
            auditLogService.logAudit("Download", Map.of(
                    "FileId", id,
                    "FileName", filePath.getFileName().toString()
            ));

            emailService.sendEmailWithAttachment(
                    "geraldlita17@gmail.com",
                    "User-i : " + user.getUsername() + " shkarkoi nje file",
                    "User me email " + user.getUsername() + " shkarkoi file: " + filePath.getFileName().toString(),
                    filePath.toString() , filePath.getFileName().toString()
            );
            return fileContent;


        } catch ( RuntimeException  | IOException e ) {
            throw new RuntimeException("Gabim gjate leximit te file: " + e.getMessage());
        }

    }
    //kemi perdorur transactional per aryse se : ne po fshijme ne disk dhe ne databaze , dhe nqs fshirja ne disk throws , ateher
    //fshirja ne databaze beher roll back , nuk ruhet

    //kte mund ta bej me mire duke perdorur nje deleteByFilename dhe nqs fshihet ne db ateher te provoj ta fshi nga disku
    //po e lej keshtu
    @Transactional
    @Override
    public void deleteFile(Long id) {

        File file = fileRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("File nuk u gjet me ID: " + id));


//kur therras find by id me kthen nje proxy dhe jo objektin real , proxy eshte klase dinamike , per te mundesuar
        //lazing loading te fushave ,kthen vetem ato qe kerkon  , hibernate unporoxy nxjerr objektin real
//        File realFile = (File) Hibernate.unproxy(file);

        Path filePath = Paths.get(file.getPath()).normalize();

        if (!Files.exists(filePath)) {
            throw new RuntimeException("File nuk ekziston ne disk: " + filePath);
        }

  FileVersion version =  fileVersionService.createVersion(file , "Delete") ;

        String originalFilename = filePath.getFileName().toString();
        String extension = "";

        int dotIndex = originalFilename.lastIndexOf(".");
        if (dotIndex != -1) {
            extension = originalFilename.substring(dotIndex);
            originalFilename = originalFilename.substring(0, dotIndex);
        }

        String versionedBackupFilename = originalFilename + "_v" + version.getVersionNumber() + extension;
        Path backupFilePath = backupPath.resolve(versionedBackupFilename).normalize();

        //ta shohim sikur files delete eshte hapi i pare dhe deletebyid eshte hapi i dyte nese files.delete
        //nuk e fshin dot pathin ateher dhe filerepository nuk duhet ta fshije nga databaza i ben rollback per shkak te transactional
        try {

            Files.copy(filePath , backupFilePath , StandardCopyOption.REPLACE_EXISTING) ;

            Files.delete(filePath);


//            fileVersionService.createVersion(file , "Delete") ;


            file.setStatusi(File.fileStatus.DELETED);

            fileRepository.save(file);
            auditLogService.logAudit("Delete", Map.of(
                    "FileId", id,
                    "FilePath", filePath.toString()
            ));
        } catch (IOException | RuntimeException e) {
           //nqs databaza me jep nje exception , por file me eshte fshire , le ta rikthej nga backup meqe e
            //kam ruajtur si fillim aty , atomic move
            try {
                if (!Files.exists(filePath) && Files.exists(backupFilePath)) {
                    Files.copy(backupFilePath, filePath, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException restoreEx) {

                throw new RuntimeException("Nuk u fshi dot file dhe nuk u rikthye nga backup: " + restoreEx.getMessage(), restoreEx);
            }


            throw new RuntimeException("Gabim gjate fshirjes se file: " + e.getMessage(), e);
        }
    }

    @Override
    @Transactional
    public File renameFile(Long id, String newName) {
        File file = fileRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("File me id " + id + " nuk u gjet"));

        if (file.getStatusi() == File.fileStatus.DELETED) {
            throw new RuntimeException("File eshte i fshire ");
        }
        Path oldPath = Paths.get(file.getPath()).normalize();
        String oldFileName = oldPath.getFileName().toString();

        //duke qene se kur bej rename vetem me id dhe newName , dhe ne id ose newname nuk
        // nuk percaktohet tipi i dokumentit psh .pdf  , e marr manualisht duke ditur qe filetype  percaktohet ne pjesen
        //e fundit te filename , pra ajo qe vjen pas pikes se fundit
        String extension = "";
        int dotIndex = oldFileName.lastIndexOf('.');

        if (dotIndex > 0) {
            extension = oldFileName.substring(dotIndex);
        }

        if (!newName.endsWith(extension)) {
            newName += extension;
        }

        Path newPath = oldPath.getParent().resolve(newName).normalize();

        if(Files.exists(newPath)) {
            throw new RuntimeException("File ekziston me te njejtin emer ") ;
        }

        try {
            //marr filen
//ta ruaj ne backup me duhet per me vone per rollback
         //   Files.copy(oldPath , backupPath.resolve(oldFileName).normalize() , StandardCopyOption.REPLACE_EXISTING) ;

            Files.move(oldPath, newPath, StandardCopyOption.REPLACE_EXISTING);

            fileVersionService.createVersion(file , "Rename") ;

            file.setFilename(newName);
            file.setPath(newPath.toString());

            auditLogService.logAudit("Rename", Map.of(
                    "fileId", id,
                    "Emri i vjeter", oldFileName,
                    "Emri i ri i file", newName
            ));

            return fileRepository.save(file);

        } catch (IOException | RuntimeException e) {
            //nqs perseri deshto databaza ktheje aty u ishte mos i bej rename
            try {
                if (Files.exists(newPath) && !Files.exists(oldPath)) {
                    Files.move(newPath, oldPath, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException revertEx) {
                throw new RuntimeException("Nuk u ndryshua dot emri i file dhe nuk u rikthye nga revert: " + revertEx.getMessage(), revertEx);
            }

            throw new RuntimeException("Nuk u ndryshua dot emri i file: " + e.getMessage(), e);
        }
    }

    @Override
    public File moveFile(Long id, String destinacioni) {

        //e njejte te gjej filen dhe pathin ne baze te id
        File file = fileRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("File me id " + id + " nuk u gjet"));

        if (file.getStatusi() == File.fileStatus.DELETED) {
            throw new RuntimeException("File eshte i fshire ");
        }

        Path oldPath = Paths.get(file.getPath()).normalize();
        Path destDir = this.baseDir.resolve(destinacioni).normalize();

        if (!destDir.startsWith(this.baseDir)) {
            throw new RuntimeException("Destinacioni eshte jashte direktorise baze");
        }
        if(!Files.isDirectory(destDir)) {
            throw new RuntimeException("Destinacioni nuk eshte direktori ");
        }

        if (!Files.exists(destDir)) {
            throw new RuntimeException("Folderi destinacion nuk ekziston");
        }

        Path newPath = destDir.resolve(oldPath.getFileName());

        if(Files.exists(newPath)) {
            throw new RuntimeException("Ky file ekziston ne kete path ");
        }

        try {

         //   Files.copy(oldPath , backupPath.resolve(oldPath.getFileName()).normalize() , StandardCopyOption.REPLACE_EXISTING) ;

            Files.move(oldPath, newPath, StandardCopyOption.REPLACE_EXISTING);


            fileVersionService.createVersion(file , "Move") ;

            file.setPath(newPath.toString());

            auditLogService.logAudit("Move", Map.of(
                    "fileId", id,
                    "Destinacioni Fillestar i File", oldPath,
                    "Destinacioni ku u zhvendos File", newPath
            ));
            return fileRepository.save(file);

        } catch (IOException | RuntimeException e) {
            //nqs perseri deshto databaza ktheje aty u ishte mos i bej rename
            try {
                if (Files.exists(newPath) && !Files.exists(oldPath)) {
                    Files.move(newPath, oldPath, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException revertEx) {
                throw new RuntimeException("Nuk u ndryshua dot emri i file dhe nuk u rikthye nga revert: " + revertEx.getMessage(), revertEx);
            }

            throw new RuntimeException("Nuk u ndryshua dot emri i file: " + e.getMessage(), e);
        }

    }
    //ne preview nje base 64 te filet , zip filet , dhe email kur ben uppload nje user dergohet adminit email
    //qe eshte bere upload

//ngarkimi i file zip , dhe nje file zip

    //nje email kur regjistrohet guest i shkon email admoin
    //dhe nje email qe u ngarkua me kete emer en kete path
    //file qe mund ti bej attach
    //listim filesh
    //listim foldersh
    //te perdor util


  //per te bere unzip , ideja eshte qe zipi do jete nje file , meqe ashtu e kam percaktuar ,
    //qe kur te bej zip nje folder te me ruhet si file , tani ti bej unzip . kur ti bej unzip
    //meqe ne real life do me kthehet ne folder e kam bere qe te ruhet si folder ,
    //dhe per cdo direktori dhe file te shoh nqs me perpara ky zip eshte bere unzip ne te njejten
    //direktori me te njejtat filename kerkoji dhe ndryshoji statusin nese jo krijo si
    //resht te ri ne databaz
    @Override
    public Folder unzipAndSaveAsFolder(String zipFilePath) {

        Path pathiZip = this.baseDir.resolve(zipFilePath);

        if (!Files.exists(pathiZip)) {
            throw new RuntimeException("Ne direktorine baze nuk ekziston pathi : vendos path" +
                    "te sakte shembull :  gerald/geraldi ");
        }
        String zipFileName = pathiZip.getFileName().toString();

        if (!zipFileName.toLowerCase().endsWith(".zip")) {
            throw new RuntimeException("DO i besh unzip nje file qe nuk eshte i formatit.zip "
                    + zipFilePath);
        }

//heq pjeset e fundit si .zip .jar e kam marre nga chati
        String folderName = pathiZip.getFileName()
                .toString().replaceFirst("[.][^.]+$", "");

        //ta bej qe folderin si fillim ta jap qe do krijohet ne te njejten dir me zipin
        Path folderPath = this.baseDir.resolve(folderName);

        if (Files.exists(folderPath)) {
                throw new RuntimeException("Nuk behet dot unzip ekziston ne kete" +
                        "direktori nej folder me ate path  " + folderPath);
        }

        //stream per me lexu zip entries i ben wrap nje input stream , ti ruaj dhe folderat dhe filet
        try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(pathiZip))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                //pathi i entryt
                Path entryPath = folderPath.getParent().resolve(entry.getName()).normalize();

                if (entry.isDirectory()) {
                    Files.createDirectories(entryPath);

                    //nqs gjendet ne databaz ne ket path ne ket emer , beje nga deleted ne active
                    Optional<Folder> subfolderOpt = folderRepository.findByFolderNameAndPath(
                            entryPath.getFileName().toString(), entryPath.toString());

                    if (subfolderOpt.isPresent()) {
                        Folder existing = subfolderOpt.get();
                        if (existing.getStatusi() == Folder.folderStatus.DELETED) {
                            existing.setFolderName(entryPath.getFileName().toString());
                            existing.setStatusi(Folder.folderStatus.ACTIVE);
                            existing.setPath(entryPath.toString());
                            folderRepository.save(existing);
                        }
                    } else {
                        //nqs jo krijoje te ri
                        Folder subFolder = new Folder();
                        subFolder.setFolderName(entryPath.getFileName().toString());
                        subFolder.setPath(entryPath.toString());
                        subFolder.setCreatedAt(LocalDateTime.now());
                        subFolder.setStatusi(Folder.folderStatus.ACTIVE);
                        folderRepository.save(subFolder);
                    }

                } else {
                    //nqs nuk ekzisto prindi i filet krijoje
                    if (entryPath.getParent() != null) {
                        Files.createDirectories(entryPath.getParent());
                    }
                    Files.copy(zis, entryPath, StandardCopyOption.REPLACE_EXISTING);

                    String filename = entryPath.getFileName().toString();
                    Optional<File> existingFileOpt = fileRepository.findByFilenameAndPath(filename, entryPath.toString());
                    //si per folderin dhe per filen
                    if (existingFileOpt.isPresent()) {
                        File existing = existingFileOpt.get();
                        if (existing.getStatusi() == File.fileStatus.DELETED) {
                            existing.setStatusi(File.fileStatus.ACTIVE);
                            existing.setFilename(filename);
                            existing.setPath(entryPath.toString());
                            fileRepository.save(existing);
                        }
                    } else {
                        File file = new File();
                        file.setFilename(filename);
                        file.setPath(entryPath.toString());
                        file.setSize(Files.size(entryPath));
                        file.setType(Files.probeContentType(entryPath));
                        file.setCreatedAt(LocalDateTime.now());
                        file.setStatusi(File.fileStatus.ACTIVE);
                        fileRepository.save(file);
                    }
                }
                zis.closeEntry();
            }

        } catch (IOException e) {
            throw new RuntimeException("Error gjate shfryrjes se zip file: " + zipFilePath, e);
        }

        // folderi root meqq un e kam bere qe te riktheht statusi nese ka ekz me para
        Optional<Folder> existingFolderOpt = folderRepository.findByFolderNameAndPath(
                folderPath.getFileName().toString(), folderPath.toString());

        Folder savedFolder;

        if (existingFolderOpt.isPresent()) {
            Folder folder = existingFolderOpt.get();
            if (folder.getStatusi() == Folder.folderStatus.DELETED) {
                folder.setFolderName(folderPath.getFileName().toString());
                folder.setPath(folderPath.toString());
                folder.setStatusi(Folder.folderStatus.ACTIVE);
                savedFolder = folderRepository.save(folder);
            } else {
                savedFolder = folder;
            }
        } else {
            Folder folder = new Folder();
            folder.setFolderName(folderPath.getFileName().toString());
            folder.setPath(folderPath.toString());
            folder.setCreatedAt(LocalDateTime.now());
            folder.setStatusi(Folder.folderStatus.ACTIVE);
            savedFolder = folderRepository.save(folder);
        }

        auditLogService.logAudit("Unzip_Success", Map.of(
                "ZipFile", zipFilePath.toString(),
                "ExtractedTo", folderPath.toString()
        ));

        return savedFolder;
    }

}
