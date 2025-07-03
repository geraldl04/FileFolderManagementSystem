package dev.al.internship.serviceImpl;

import dev.al.internship.dtos.FileDto;
import dev.al.internship.dtos.FolderDto;
import dev.al.internship.entity.File;
import dev.al.internship.entity.FileStorageProperties;
import dev.al.internship.entity.Folder;
import dev.al.internship.repository.FileRepository;
import dev.al.internship.repository.FolderRepository;
import dev.al.internship.service.AuditLogService;
import dev.al.internship.service.FolderService;
import dev.al.internship.service.FolderVersionService;
import dev.al.internship.service.ZipService;
import jakarta.annotation.PostConstruct;
import jakarta.transaction.Transactional;
import lombok.AllArgsConstructor;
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
    private FolderVersionService folderVersionService;

    @Autowired
    private FileRepository fileRepository;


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
                throw new RuntimeException("Folderi jashte direktorise baze");
            }
//pasi psh ne desktop ka file qe nuk ekzisotjne ne db por ekzistojne ne direktori
//            Folder existingFolder = folderRepository.findByPath(folderPath.toString());
//
//            if (existingFolder != null) {
//                throw new RuntimeException("Folderi ekziston ne DB ");
//            }

            if (Files.exists(folderPath)) {
                throw new RuntimeException("Folderi ekziston ne ate path");
            }

            Optional<Folder> existingFolderOpt = folderRepository.findByFolderNameAndPath
                    (folderPath.getFileName().toString(), folderPath.toString());
            if (existingFolderOpt.isPresent()) {

                Folder folderiEkzistus = existingFolderOpt.get();
                if (folderiEkzistus.getStatusi() == Folder.folderStatus.ACTIVE) {
                    throw new RuntimeException("Folderi ekziston ne ate path , ne databaze dhe eshte aktiv ");
                } else {
                    Files.createDirectories(folderPath);

                    folderiEkzistus.setPath(folderPath.toString());
                    folderiEkzistus.setStatusi(Folder.folderStatus.ACTIVE);
                    folderiEkzistus.setFolderName(folderPath.getFileName().toString());
                    folderRepository.save(folderiEkzistus);

                    return folderiEkzistus;
                }
            } else {
                Files.createDirectories(folderPath);

//get filename do jete pjesa me e larget e pathit pra e fundit
                Folder folder = new Folder();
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
            throw new RuntimeException("Nuk u krijua folderi: " + e.getMessage());
        }
    }


    @Override
    public Folder renameFolder(String path, String newName) {
        try {

            //eshte perdorur resolve sibling the i ben resolve ne baze te pathit prind , pra zevenson el e fundit te pathit me new name
            //psh nese kemi current path test/test2 new folder do jete test/newName
            Path currentFolderPath = baseDir.resolve(path).normalize();
            Path newFolderPath = currentFolderPath.resolveSibling(newName);


            if (!Files.exists(currentFolderPath)) {

                throw new RuntimeException("Folderi qe do ti besh rename nuk ekziston " + currentFolderPath);
            }

            if(Files.exists(newFolderPath) ) {

                throw new RuntimeException("Pathi i ri ekziston " +  newFolderPath ) ;
            }

            if(currentFolderPath.equals(newFolderPath)) {

                throw new RuntimeException(" Po tenton te besh rename me te njejtin emer " + newFolderPath ) ;

            }
            //atomic move do thote qe nese move eshte i suskesshem si funksion  , folderi do jete ne lokationin e ri
            //perndryshe nese move deshton , asgje nuk do ndryshoje , shmang partial move
            Folder folder = folderRepository.findByPath(currentFolderPath.toString());

            if (folder==null ||  (folder.getStatusi() == Folder.folderStatus.DELETED) ){
                throw new RuntimeException("Folder eshte i fshire dhe nuk zhvendoset dot ");
            }


            Files.move(currentFolderPath, newFolderPath , StandardCopyOption.ATOMIC_MOVE);


            folder.setFolderName((newName));
            folder.setPath(newFolderPath.toString());

            Folder savedFolder = folderRepository.save(folder);

            auditLogService.logAudit("RenameFolder_Sukses", Map.of(
                    "Pathi vjeter", currentFolderPath.toString(),
                    "Pathi i ri", newFolderPath.toString(),
                    "Emri i ri", newName
            ));

            return savedFolder;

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
            if (!Files.exists(currentFolderPath)) {
                throw new RuntimeException("Folderi qe do te fshish nuk ekziston " + currentFolderPath);
            }

            //per ta zgjidhru me duhet te hyj ne te gjitha rruget e folderit dhe ti fshij nga fundi
            //walk me kthen nje Stream<pPath> me gjithe skedaret dhe folderat ne menyre rekursive (si me thn te renditura)
            //.sorted meqe e rekursive qe femijet te fshihen para duhet rendi reverse
            Folder folder = folderRepository.findByPath(currentFolderPath.toString());

            if (folder==null ||  (folder.getStatusi() == Folder.folderStatus.DELETED) ) {
                throw new RuntimeException("Folderi nuk u gjet ne databaze  " + currentFolderPath);
            }
//walk perdor dfs , run si me than folderin prind me pas cfare ka folderi brenda po ngaqe duhet te fshij femijet
            //i bej reverse stream te path
            List<File> filesInFolder = fileRepository.findAllByPathStartingWith(currentFolderPath.toString());
            for (File file : filesInFolder) {
                file.setStatusi(File.fileStatus.DELETED);
                fileRepository.save(file);
            }

            Path pathiPerfundimtar = currentFolderPath.getFileName() ;

            Path backupTarget = Paths.get(fileStorageProperties.getBackupPath())
                    .resolve(pathiPerfundimtar)
                    .normalize();

            folderVersionService.copyFolderRecursive(currentFolderPath , backupTarget);

            //krijoj versionin ne db , dhe e ruaj si kopje ne backup
            folderVersionService.createVersion(folder , "Delete") ;




            Files.walk(currentFolderPath )
                    .sorted(Comparator.reverseOrder())
                    //e kthen cdo path ne file qe te perdoret delete
                    .map(Path::toFile)
                    .forEach(java.io.File::delete);


            folder.setStatusi(Folder.folderStatus.DELETED);
            auditLogService.logAudit("DeleteFolder_Sukses", Map.of("Path", currentFolderPath.toString()));

        }catch (IOException e) {
            throw new RuntimeException("Nuk u fshi dot  folderi: " + e.getMessage());
        }

    }

    @Override
    public Folder moveFolder(String currentPath, String destinationPath) {
        try {
//e njejte si te file
            Path source = baseDir.resolve(currentPath).normalize();
            Path destination = baseDir.resolve(destinationPath).normalize() ;

            if (!Files.exists(source) ) {
                auditLogService.logAudit("MoveFolder_BurimiNukEkziston", Map.of("Source", source.toString()));
                throw new RuntimeException("Burimi  nuk ekziston  " + source);
            }
            if (!Files.isDirectory(source)) {
//                auditLogService.logAudit("MoveFolder_BurimiNukEshtFolder", Map.of("Source", source.toString()));
                throw new RuntimeException("Burimi  nuk eshte folder  " + source);
            }

            if (!Files.exists(destination) ) {

                throw new RuntimeException("Folderi destinacion  nuk ekziston " + destination);
            }
            if ( !Files.isDirectory(destination)) {

                throw new RuntimeException("Folderi destinacion nuk eshte direktori" + destination);
            }

            Path finalDestination = destination.resolve(source.getFileName());

            if (Files.exists(finalDestination)) {

                throw new RuntimeException("Folderi  me ket destinacion (emer) ekziston " + finalDestination);
            }

            Folder folder = folderRepository.findByPath(source.toString());

            if (folder == null ||  (folder.getStatusi() == Folder.folderStatus.DELETED) ) {
                auditLogService.logAudit("MoveFolder_FolderNukU GjetNeDB", Map.of("Source", source.toString()));
                throw new RuntimeException("Folder nuk u gjet ne DB  " + source);
            }

            Files.move(source, finalDestination, StandardCopyOption.REPLACE_EXISTING);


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
        throw new RuntimeException("Nuk u fshi dot  folderi: " + e.getMessage());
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
                   dto.setFolderPath(file.toString());
                   dto.setFolderName(file.getFileName().toString());
                   lista.add(dto);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            throw new RuntimeException(e);
        } return lista ;
    }

//mund te duhet qe te ruaj nje nje folder zip ne db te shikoj si mund te jete me e mira
    @Override
    public void ktheFolderNeZip(String sourceDirPath) {
     //te marr burimin duke i bere normalize
        Path sourcePath = baseDir.resolve(sourceDirPath).normalize();

        if (!Files.exists(sourcePath) || !Files.isDirectory(sourcePath)) {
            throw new RuntimeException("Direktoria burim nuk ekz ose nuk eshte dir" + sourcePath);
        }
        //te marr dest
        String zipFileName = sourcePath.getFileName().toString() + ".zip";

        Path zipPath = sourcePath.getParent().resolve(zipFileName).normalize();

        if (Files.exists(zipPath)) {
            throw new RuntimeException("Ky zip file ekziston ne kete path " + zipPath);
        }
        //therras metoden .
        zipService.zipDirectory(sourcePath.toString(), zipPath.toString());

        auditLogService.logAudit("ZipFolder_Sukses", Map.of(
                "SourceDir", sourcePath.toString(),
                "ZipFilePath", zipPath.toString()
        ));
    }



}
