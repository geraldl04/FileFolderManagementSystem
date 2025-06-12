package dev.al.internship.serviceImpl;

import dev.al.internship.entity.File;
import dev.al.internship.entity.FileStorageProperties;
import dev.al.internship.repository.FileRepository;
import dev.al.internship.service.FileService;
import jakarta.annotation.PostConstruct;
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

    @Override
    public void deleteFile(String fileName) {
        try {
            Path filePath = baseDir.resolve(fileName).normalize();
            Files.deleteIfExists(filePath);
            fileRepository.deleteByFilename(fileName);
        } catch (IOException e) {
            throw new RuntimeException("File nuk u fshi dot" + fileName);
        }
    }

    @Override
    public File renameFile(String oldName, String newName) {
        try {
            //ka nje problem qe kur bej rename nuk me ruhet kontenti dhe ndryshon tipi i file
            //ta bej rename po ta bej me te njejtin tip file
            //do e shikoj pak me vone
            Path oldPath = baseDir.resolve(oldName).normalize();
            Path newPath = baseDir.resolve(newName).normalize();

            //move metode e gatshme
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
