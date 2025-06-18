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
    }

    @Override
    public File saveFile(File file) {
        return fileRepository.save(file);
    }


    @Override
    public File uploadFile(MultipartFile multipartFile) {
    //te provoj te marr filename duke perdorur met e gatshme te multipartfile interface
        try {
            String fileName = multipartFile.getOriginalFilename();
            if(fileName == null || fileName.isEmpty()) {
                throw new RuntimeException("File i gabuar") ;
            }

    //resolve kthen pathin qe ka qene der ne ato momente duke i shtuar percaktimi
    //nga resolve qe ne kete rast filename pra C/user/user/desktop/files + /emriFiletQeBehetUpload

            Path targetDirectory = this.baseDir.resolve(fileName); //pathi ku do ruhet file ne disk

    //kopjo kontentin e file qe do behet upload ne target Directory , nqs ekzisto nje file me te njejtin emer
            //beji overwrite
            Files.copy(multipartFile.getInputStream(), targetDirectory, StandardCopyOption.REPLACE_EXISTING);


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
    public File uploadFileToPath(MultipartFile multipartFile , String pathiRelativ){

        try {
            String fileName = multipartFile.getOriginalFilename();
            if(fileName == null || fileName.isEmpty()) {
                throw new RuntimeException("File i gabuar") ;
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
    public byte[] downloadFile(String fileName) {
//.normalize perdoret nqs ka .. . per te treguar direktorine dhe prindin e saj , normalize i eliminon ato
        try {
            Path pathFile = this.baseDir.resolve(fileName).normalize();
            return Files.readAllBytes(pathFile) ; //kthen nje arraye bytesh lexuar nga file
        }catch (IOException e) {
            throw new RuntimeException(" FIle ose nuk u gjet ose nuk u lexua dot " );
        }

    }
    //kemi perdorur transactional per aryse se : ne po fshijme ne disk dhe ne databaze , dhe nqs fshirja ne disk throws , ateher
    //fshirja ne databaze beher roll back , nuk ruhet

    //kte mund ta bej me mire duke perdorur nje deleteByFilename dhe nqs fshihet ne db ateher te provoj ta fshi nga disku
    //po e lej keshtu
    @Transactional
    @Override
    public void deleteFile(String fileName) {
        try {
            Path filePath = baseDir.resolve(fileName).normalize();
            //ta shohim sikur files delete eshte hapi i pare dhe deletebyfilename eshte hapi i dyte nese files.delete
            //nuk e fshin dot pathin ateher dhe filerepo nuk duhet ta fshije nga databaza i ben rollback
            Files.delete(filePath);
            fileRepository.deleteByFilename(fileName);
        } catch (IOException e) {
            throw new RuntimeException("File nuk u fshi dot " + baseDir.resolve(fileName).normalize());
        }
    }

    @Override
    public File renameFile(String oldName, String newName) {
        try {
            //ka nje problem qe kur bej rename nuk me ruhet kontenti dhe ndryshon tipi i file
            //ta bej rename po ta bej me te njejtin tip file
            //do e shikoj pak me vone

            //ne rastet kur ne rename  useri psh nuk do shenoje .docx ose .pdf ose.jpg etj
            String extension = "";
            //te marr indeksin e pikes se fundit qe praktikisht me jep . ku percak lloji i filet
            int dotIndex = oldName.lastIndexOf('.');

            if (dotIndex > 0) {
                extension = oldName.substring(dotIndex);
            }

            //nqs emri i ri nuk e permban kte .pdf ose .word , shtoja
            if (!newName.endsWith(extension)) {
                newName += extension;
            }

            Path oldPath = baseDir.resolve(oldName).normalize();
            Path newPath = baseDir.resolve(newName).normalize();

            Files.move(oldPath, newPath, StandardCopyOption.REPLACE_EXISTING);

            File file = fileRepository.findByFilename(oldName)
                    .orElseThrow(() -> new RuntimeException("File nuk u gjet "));
            file.setFilename(newName);
            file.setPath(newPath.toString());

            return fileRepository.save(file);
        } catch (IOException e) {
            throw new RuntimeException("Nuk u ndryshua dot emri  ");
        }
    }

    @Override
    public File moveFile(String burimi, String destinacioni) {
        try {
            Path pathiBurim = baseDir.resolve(burimi).normalize();

            //do ktheje pathin duke marre si baze destinacionin po pa ndryshuar fundin pra emrin e filet
            Path pathiDestinacion = Paths.get(destinacioni).resolve(pathiBurim.getFileName());

            //krijo destiacionin nqs nuk ekzisto
            if(!Files.exists(pathiDestinacion)) {
                Files.createDirectories(pathiDestinacion.getParent());
            }

            Files.move(pathiBurim, pathiDestinacion, StandardCopyOption.REPLACE_EXISTING);

            File file = fileRepository.findByFilename(burimi)
                    .orElseThrow(() -> new RuntimeException("File nuk u gjet "));

            file.setPath(pathiDestinacion.toString());

            return fileRepository.save(file);
        } catch (IOException e) {
            throw new RuntimeException("File nuk u leviz dot  " );
        }

    }

}
