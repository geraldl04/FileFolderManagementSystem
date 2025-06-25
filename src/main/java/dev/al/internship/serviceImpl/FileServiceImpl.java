package dev.al.internship.serviceImpl;

import dev.al.internship.entity.File;
import dev.al.internship.entity.FileStorageProperties;
import dev.al.internship.repository.FileRepository;
import dev.al.internship.service.FileService;
import jakarta.annotation.PostConstruct;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Stream;

@Service
public class FileServiceImpl implements FileService {

    @Autowired
    private FileRepository fileRepository;

    @Autowired
    private FileStorageProperties fileStorageProperties;

    private Path baseDir;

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

//        Path backupDir = this.baseDir.resolve("backups");
//        try {
//            Files.createDirectories(backupDir);
//        } catch (IOException e) {
//            throw new RuntimeException("Nuk u krijua dot direktoria Backup ", e);
//        }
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
            return Files.readAllBytes(filePath);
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

        Path filePath = Paths.get(file.getPath()).normalize();

        if (!Files.exists(filePath)) {
            throw new RuntimeException("File nuk ekziston ne disk: " + filePath);
        }
        //ta shohim sikur files delete eshte hapi i pare dhe deletebyid eshte hapi i dyte nese files.delete
        //nuk e fshin dot pathin ateher dhe filerepository nuk duhet ta fshije nga databaza i ben rollback per shkak te transactional
        try {

            Files.delete(filePath);
            fileRepository.deleteById(id);
        } catch (IOException e) {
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
            return fileRepository.save(file);

        } catch (IOException e) {
            throw new RuntimeException("File nuk u leviz dot: " + e.getMessage());
        }

    }

//    @Override
//    public File restoreFileFromBackup(Long fileId) {
//
//        File file = fileRepository.findById(fileId)
//                .orElseThrow(() -> new RuntimeException("File nuk u gjet me ID: " + fileId));
//
//        Path filePath = Paths.get(file.getPath()).normalize();
//        String fileName = filePath.getFileName().toString();
//
//        Path backupFilePath = this.baseDir.resolve("backups").resolve(file.getFilename());
//
//        if(!Files.exists(backupFilePath)) {
//            throw new RuntimeException("Backup file nuk u gjet me ID: " + fileId);
//        }
//        try (Stream<Path> backupFiles = Files.list(backupFilePath)) {
//            Optional<Path> latestBackup = backupFiles
//                    .filter(p -> p.getFileName().toString().endsWith(".bak"))
//                    .max(Comparator.comparing(p -> p.toFile().lastModified()));
//
//            if (latestBackup.isEmpty()) {
//                throw new RuntimeException("Nuk u gjet asnjë backup për file: " + file.getFilename());
//            }
//
//            Files.copy(latestBackup.get(), filePath, StandardCopyOption.REPLACE_EXISTING);
//
//            return file;
//        } catch (IOException e) {
//            throw new RuntimeException("Gabim gjatë restaurimit nga backup: " + e.getMessage());
//        }
//    }


}
