package dev.al.internship.serviceImpl;

import dev.al.internship.entity.FileStorageProperties;
import dev.al.internship.entity.Folder;
import dev.al.internship.repository.FileRepository;
import dev.al.internship.repository.FolderRepository;
import dev.al.internship.service.FolderService;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.Comparator;


@Service
public class FolderServiceImpl implements FolderService {

    @Autowired
    private FileStorageProperties fileStorageProperties;

    @Autowired
    private FolderRepository folderRepository;


    private Path baseDir;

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
    public Folder createFolder(String path) {
//logjika njesoj me filet
        try {
            Path folderPath = baseDir.resolve(path).normalize();
            if(!Files.exists(folderPath)) {
                Files.createDirectories(folderPath) ;
            }
//get filename do jete pjesa me e larget e pathit pra e fundit
            Folder folder = new Folder();
            folder.setFolderName(folderPath.getFileName().toString());
            folder.setPath(folderPath.toString());
            folder.setCreatedAt(LocalDateTime.now());

            return folderRepository.save(folder) ;

        }catch (IOException e) {
            throw new RuntimeException("Nuk u krijua folderi: " + e.getMessage());
        }
    }

    @Override
    public Folder renameFolder(String path, String newName) {
        try {

            //eshte perdorur resolve sibling the i ben resolve ne baze te prindit , pra zevenson el e fundit te pathit me new name
            //psh nese kemi current path test/test2 new folder do jete test/newName
            Path currentFolderPath = baseDir.resolve(path).normalize();
            Path newFolderPath = currentFolderPath.resolveSibling(newName);

            //atomic move do thote qe nese move eshte i suskesshem si funksion  , folderi do jete ne lokationin e ri
            //perndryshe nese move deshton , asgje nuk do ndryshoje , shmang partial move
            Files.move(currentFolderPath, newFolderPath , StandardCopyOption.ATOMIC_MOVE);


            Folder folder = folderRepository.findByPath(currentFolderPath.toString());
            folder.setFolderName((newName));
            folder.setPath(newFolderPath.toString());

            return folderRepository.save(folder);

        }catch (IOException e) {
            throw new RuntimeException("Nuk u be rename folderi: " + e.getMessage());
        }
    }

    @Override
    public void deleteFolder(String path) {

        try {

            Path currentFolderPath = baseDir.resolve(path).normalize();
  //kur e bera keshtu me fshihej vetem nese folderi ishte bosh nese ka direktori brenda ateher jo
//            if(Files.exists(currentFolderPath)) {
//                Files.delete(currentFolderPath);
//            }

            //per ta zgjidhru me duhet te hyj ne te gjitha rruget e folderit dhe ti fshij nga fundi
            //walk me kthen nje Stream<pPath> me gjithe skedaret dhe folderat ne menyre rekursive (si me thn te renditura)
            //.sorted meqe e rekursive qe femijet te fshihen para duhet rendi reverse
            Files.walk(currentFolderPath )
                    .sorted(Comparator.reverseOrder())
                    //e kthen cdo path ne file qe te perdoret delete
                    .map(Path::toFile)
                    .forEach(java.io.File::delete);

            folderRepository.delete(folderRepository.findByPath(currentFolderPath.toString()));

        }catch (IOException e) {
            throw new RuntimeException("Nuk u fshi dot  folderi: " + e.getMessage());
        }

    }

    @Override
    public Folder moveFolder(String currentPath, String destinationPath) {
        try {
//e njejte si te file
            Path source = baseDir.resolve(currentPath).normalize();
            Path destination = baseDir.resolve(destinationPath).normalize().resolve(source.getFileName());

            if (!Files.exists(destination)) {
                Files.createDirectories(destination.getParent());
            }

            Files.move(source, destination, StandardCopyOption.REPLACE_EXISTING);

            Folder folder = folderRepository.findByPath(source.toString());
            folder.setPath(destination.toString());
            folder.setFolderName(destination.getFileName().toString());

            return folderRepository.save(folder);

    }catch (IOException e) {
        throw new RuntimeException("Nuk u fshi dot  folderi: " + e.getMessage());
    }

}
}
