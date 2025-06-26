package dev.al.internship.serviceImpl;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.al.internship.entity.File;
import dev.al.internship.entity.FileStorageProperties;
import dev.al.internship.entity.FileVersion;
import dev.al.internship.repository.FileRepository;
import dev.al.internship.repository.FileVersionRepository;
import dev.al.internship.security.SecurityUtil;
import dev.al.internship.service.AuditLogService;
import dev.al.internship.service.FileService;
import dev.al.internship.service.FileVersionService;
import jakarta.annotation.PostConstruct;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.hibernate.Hibernate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Map;


@Service
@RequiredArgsConstructor //gjeneron per fushat finale
public class FileServiceImpl implements FileService {

    private final FileRepository fileRepository;
    private final FileStorageProperties fileStorageProperties;
    private final AuditLogService auditLogService;

    private final FileVersionRepository fileVersionRepository;

    private Path baseDir;

    //ne formatet json perdoret ObjectMapper per te serializuar responses , dhe deserialize requests
    @Autowired
    private ObjectMapper objectMapper;

    //perdoret per ti bere mark nje metode dhe i thot spring qe ekzekutoje kete metod pasi ke bere dependency
    //injection por para se klasa te perdoret si service , mund te perdoret vetem nje metode e tille per klase
    //duhet te ktheje void , pa parametra
    @PostConstruct
    public void init() {
        this.baseDir = Paths.get(fileStorageProperties.getRootPath()).toAbsolutePath().normalize();
        try {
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


    @Override
    public File uploadFile(MultipartFile multipartFile) {
        //te provoj te marr filename duke perdorur met e gatshme te multipartfile interface
        try {
            String fileName = multipartFile.getOriginalFilename();
            if (fileName == null || fileName.isEmpty()) {
                throw new RuntimeException("File i gabuar");
            }

            //resolve kthen pathin qe ka qene der ne ato momente duke i shtuar percaktimi
            //nga resolve qe ne kete rast filename pra C/user/user/desktop/files + /emriFiletQeBehetUpload

            Path targetDirectory = this.baseDir.resolve(fileName); //pathi ku do ruhet file ne disk

            //kopjo kontentin e file qe do behet upload ne target Directory , nqs ekzisto nje file me te njejtin emer
            //beji overwrite
            Files.copy(multipartFile.getInputStream(), targetDirectory, StandardCopyOption.REPLACE_EXISTING);

            auditLogService.logAudit("Upload ne direktorine baze " , Map.of("Filename" , multipartFile.getOriginalFilename() ,
                    "Kontwnti i file : " , multipartFile.getContentType() , "Size i file" , multipartFile.getSize())) ;
            // backupFile(targetDirectory);

            //kte file ta ruaj dhe ne databaz pervecse ne disk
            File file = new File();
            file.setFilename(fileName);
            file.setPath(targetDirectory.toString());
            file.setSize(multipartFile.getSize());
            file.setType(multipartFile.getContentType());
            return fileRepository.save(file);

        } catch (IOException e) {
            throw new RuntimeException("Nuk u be dot upload file .  Error: " + e.getMessage());
        }
    }


    //kte uploadin e dyte po e marr si path relativ , pra do behet upload brenda direktorise se madhe qe e kemi percak si base dir
    //por se ku e caktojm vete , idea eshte njesoj me uploadin e pare

    @Override
    public File uploadFileToPath(MultipartFile multipartFile, String pathiRelativ) {

        try {
            String fileName = multipartFile.getOriginalFilename();
            if (fileName == null || fileName.isEmpty()) {
                throw new RuntimeException("File i gabuar");
            }


//per te ndaluar kalimin ne direktori te tjera
            if (pathiRelativ.contains("..") || pathiRelativ.contains(":/") ||
                    pathiRelativ.contains("\\") || pathiRelativ.startsWith("/")) {
                throw new RuntimeException("Permabn karak te ndaluara");
            }

//te marr pathin dhe nqs nuk ekzisto ta krijoj si direktori me pas ti bej resolve sipas emrit te filet qe ti bej copy
            Path destinationDir = this.baseDir.resolve(pathiRelativ).normalize();

            if (!destinationDir.startsWith(this.baseDir)) {
                throw new RuntimeException("Pathi eshte jashte direktorise ");
            }

            if (!Files.exists(destinationDir)) {
                Files.createDirectories(destinationDir);
            }


            Path targetDir = destinationDir.resolve(fileName);

            Files.copy(multipartFile.getInputStream(), targetDir, StandardCopyOption.REPLACE_EXISTING);
            auditLogService.logAudit("Upload ne direktorine destinacion " , Map.of("Filename" , multipartFile.getOriginalFilename() ,
                    "Kontwnti i file : " , multipartFile.getContentType() ,
                    "Size i file" , multipartFile.getSize() , "Pathi ku do ruhet" , destinationDir)) ;

            File file = new File();
            file.setFilename(fileName);
            file.setPath(targetDir.toString());
            file.setSize(multipartFile.getSize());
            file.setType(multipartFile.getContentType());

            return fileRepository.save(file);


        } catch (IOException e) {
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


        if (!Files.exists(filePath)) {
            throw new RuntimeException("File nuk ekziston ne disk: " + filePath);
        }
//.normalize perdoret nqs ka .. . per te treguar direktorine dhe prindin e saj , normalize i eliminon ato
        try {
            byte [] fileContent = Files.readAllBytes(filePath);
            auditLogService.logAudit("Download" , Map.of("Id e file qe u shkarkua" , id )) ;
            return fileContent ;

        } catch (IOException e) {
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
        File realFile = (File) Hibernate.unproxy(file);

        Path filePath = Paths.get(file.getPath()).normalize();

        if (!Files.exists(filePath)) {
            throw new RuntimeException("File nuk ekziston ne disk: " + filePath);
        }
        //ta shohim sikur files delete eshte hapi i pare dhe deletebyid eshte hapi i dyte nese files.delete
        //nuk e fshin dot pathin ateher dhe filerepository nuk duhet ta fshije nga databaza i ben rollback per shkak te transactional
        try {

            Files.delete(filePath);
            fileRepository.deleteById(id);
            auditLogService.logAudit("Delete" , Map.of("Id e filet qe u fshi " , id )) ;
        } catch (IOException e) {
            e.printStackTrace();
            throw new RuntimeException("File nuk u fshi dot nga disku: " + filePath);
        }
    }

    @Override
    public File renameFile(Long id, String newName) {
        try {
            //marr filen
            File file = fileRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("File me id " + id + " nuk u gjet"));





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

            Files.move(oldPath, newPath, StandardCopyOption.REPLACE_EXISTING);

            file.setFilename(newName);
            file.setPath(newPath.toString());

            auditLogService.logAudit("Rename" , Map.of("fileId" , id , "Emri i vjeter" ,
                    oldFileName , "Emri i ri i file " , newName)) ;

            return fileRepository.save(file);

        } catch (IOException e) {
            throw new RuntimeException("Nuk u ndryshua dot emri i file: " + e.getMessage());
        }
    }

    @Override
    public File moveFile(Long id, String destinacioni) {

        //e njejte te gjej filen dhe pathin ne baze te id
        File file = fileRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("File me id " + id + " nuk u gjet"));




        Path oldPath = Paths.get(file.getPath()).normalize();
        Path destDir = this.baseDir.resolve(destinacioni).normalize();



        try {

            if (!Files.exists(destDir)) {
                Files.createDirectories(destDir);
            }

            Path newPath = destDir.resolve(oldPath.getFileName());

            Files.move(oldPath, newPath, StandardCopyOption.REPLACE_EXISTING);


            file.setPath(newPath.toString());
            auditLogService.logAudit("Move" , Map.of("fileId" , id , "Destinacioni Fillestar : " ,
                    oldPath , "Destinacioni ku u zhvendos " , newPath)) ;
            return fileRepository.save(file);

        } catch (IOException e) {
            throw new RuntimeException("File nuk u leviz dot: " + e.getMessage());
        }

    }

    public File rollbackToVersion(Long fileId, int versionNumber) {
        File file = fileRepository.findById(fileId)
                .orElseThrow(() -> new RuntimeException("File not found"));

        FileVersion version = fileVersionRepository.findByFile_IdOrderByVersionNumberDesc(fileId)
                .stream().filter(v -> v.getVersionNumber() == versionNumber)
                .findFirst().orElseThrow(() -> new RuntimeException("Version not found"));




        Path oldPath = Paths.get(file.getPath());
        Path versionPath = Paths.get(version.getPath());

        try {
            Files.copy(versionPath, oldPath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            System.out.println("path + " + oldPath + " -> " + versionPath);
            throw new RuntimeException("Rollback failed", e);
        }


        file.setFilename(version.getFilename());
        file.setPath(oldPath.toString());
        return fileRepository.save(file);
    }





}
