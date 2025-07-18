package dev.al.internship.serviceImpl;

import dev.al.internship.dtos.PermissionDto;
import dev.al.internship.dtos.PermissionRequestDto;
import dev.al.internship.entity.*;
import dev.al.internship.repository.FileRepository;
import dev.al.internship.repository.FolderRepository;
import dev.al.internship.repository.PermissionRequestRepository;
import dev.al.internship.security.SecurityUtil;
import dev.al.internship.service.PermissionService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PermissionServiceImpl implements PermissionService {

    private final FileRepository fileRepository;
    private final FolderRepository folderRepository;
    private final PermissionRequestRepository requestRepository;
    private final PermissionRequestRepository permissionRequestRepository;

    //per te bere nje kerkese , te validoj nese kerkesa e sakte , te shoh nese skam pending nje kerkese tjeter per te njejtin folder
    //dhe te kontrolloj qe sjam pronar se ska vlere qe pronari te kerkoje permission per folderin e vet
    @Override
    @Transactional
    public ResponseEntity<?> requestPermission(PermissionDto dto) {
        //te marr userin qe po e ben kete kerkse
        User kerkuesi = SecurityUtil.getCurrentUser();

        if (kerkuesi == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User jo i autentikuar");
        }
        //te marr pergjigjen qe me vjen nga validate , nese eshte ok vazhdo me pjesen tjeter
        ResponseEntity<ApiResponse<?>> validationResponse = validateTarget(dto , kerkuesi);
        if (validationResponse != null) {
            return validationResponse;
        }
//nqs do e kem nje kerkese me kete satus mos lejo te bej prap kerkese
        Optional<PermissionRequest> existing = requestRepository.findByDerguesiAndTargetIdAndTargetTypeAndStatus(
                kerkuesi, dto.getTargetId(), dto.getTargetType(), PermissionRequest.Status.PENDING
        );

        if (existing.isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ResponseUtil.error("ke nje kerkese pending per " +
                                    dto.getTargetType() + " me id " + dto.getTargetId(),
                            null));
        }
        Optional<PermissionRequest> approvedRequest =
                requestRepository.findByDerguesiAndTargetIdAndTargetTypeAndStatus(
                        kerkuesi, dto.getTargetId(), dto.getTargetType(), PermissionRequest.Status.APPROVED) ;

        if (approvedRequest.isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ResponseUtil.error("ke nje kerkese approved per " +
                                    dto.getTargetType() + " me id " + dto.getTargetId(),
                            null));
        }

        if ("folder".equalsIgnoreCase(dto.getTargetType())) {
            createPermissionRequestsForFolderAndChildren(dto);
        }  else {

            //te marr ownerin nga file ose repository
            //te krijoj nje row ne tabelen e kerkesave
            PermissionRequest newRequest = new PermissionRequest();
            newRequest.setDerguesi(kerkuesi);
            newRequest.setTargetId(dto.getTargetId());
            newRequest.setTargetType(dto.getTargetType());
            newRequest.setStatus(PermissionRequest.Status.PENDING);
            newRequest.setCreatedAt(LocalDateTime.now());

            User owner = ktheOwnerinEFileOseFolder(dto);
            if (owner != null) {
                newRequest.setOwner(owner);
            }

            requestRepository.save(newRequest);
        }

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ResponseUtil.success("Kerkesa per permission eshte derguar me " +
                        "sukses perkete folder ", dto, null));

    }

    @Override
    @Transactional
    public ResponseEntity<?> handlePermissions(Long id, String action) {
        User currentUser = SecurityUtil.getCurrentUser();
       ResponseEntity<ApiResponse<?>> rezultati =  validateIdAndActionWithUser(id , action , currentUser ) ;
       if(rezultati != null) {
           return rezultati;
       }

       PermissionRequest kerkesa = requestRepository.findById(id).orElseThrow(()-> new RuntimeException("Kerkesa nuk u gjet "));
        if (kerkesa.getStatus() != PermissionRequest.Status.PENDING) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ResponseUtil.error("Kjo kerkese eshte trajtuar me pare", kerkesa));
        }

        if ("folder".equalsIgnoreCase(kerkesa.getTargetType())) {
            return handleSubfoldersAndSubfilesPermission(kerkesa, action);
        }
        return handleSingleFilePermission(kerkesa, action);

    }

    private ResponseEntity<?> handleSubfoldersAndSubfilesPermission(PermissionRequest parentRequest, String action) {
        Folder parentFolder = folderRepository.findById(parentRequest.getTargetId())
                .orElseThrow(() -> new RuntimeException("Folder nuk u gjet."));

        List<PermissionRequest> children = requestRepository.findByParentRequest(parentRequest);
        if (children.isEmpty()) {
            return handleSingleFilePermission(parentRequest, action);
        }

        for (PermissionRequest child : children) {
            if (child.getStatus() == PermissionRequest.Status.PENDING) {
                handleSingleFilePermission(child, action);
            }
        }

        return handleSingleFilePermission(parentRequest, action);
    }

    private ResponseEntity<?> handleSingleFilePermission(PermissionRequest req, String action) {
        if ("approve".equalsIgnoreCase(action)) {
            req.setStatus(PermissionRequest.Status.APPROVED);
        } else if ("reject".equalsIgnoreCase(action)) {
            req.setStatus(PermissionRequest.Status.DENIED);
        }
        requestRepository.save(req);
        return ResponseEntity.ok(ResponseUtil.success("kerkesa u trajtua me sukses.", req, null));
    }



    @Override
    public ResponseEntity<?> getMyRequests() {

        User derguesiIKerkeses = SecurityUtil.getCurrentUser();
        if(derguesiIKerkeses == null){
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User jo i autentikuar");
        }
        List<PermissionRequest> requests = requestRepository.findByDerguesi
                ( derguesiIKerkeses) ;

        if (requests.isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Nuk u gjet kerkese per kete dergues "
                    + derguesiIKerkeses.getId());
        }
        List<PermissionRequestDto> dtos = requests.stream()
                .map(p -> new PermissionRequestDto(
                        p.getId() ,
                        p.getTargetId() ,
                        p.getTargetType(),
                        p.getStatus().name(),
                        null
                ))
                .toList();

        return ResponseEntity.ok(dtos);

    }

    @Override
    public ResponseEntity<?> getPermissionsToHandle() {


            User pronari = SecurityUtil.getCurrentUser();
            if(pronari == null){
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User jo i autentikuar");
            }
            //te marr vetem permissions me sttatus pending dhe qe me perkasin mua
            List<PermissionRequest> requests = requestRepository.findByOwnerAndStatus(pronari , PermissionRequest.Status.PENDING) ;


            if (requests.isEmpty()) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Nuk u gjeten kerkesa per tu pranuar per kete pronar id "
                        + pronari.getId());
            }
            List<PermissionRequestDto> dtos = requests.stream()
                    .map(p -> new PermissionRequestDto(
                            p.getId() ,
                            p.getTargetId() ,
                            p.getTargetType(),
                            p.getStatus().name() ,
                            p.getDerguesi().getEmail()
                    ))
                    .toList();

            return ResponseEntity.ok(dtos);

    }

    //validimi perpara se te beje nje kerkese per permission te nje file apo folderi
    private ResponseEntity<ApiResponse<?>> validateTarget(PermissionDto dto, User kerkuesi) {

        if (dto.getTargetId() == null || dto.getTargetId() < 0) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ResponseUtil.error("Vendos sakte id", null));
        }
//te kerkoj te gjej file nqs ekzisto , file target , dhe nqs bej kerkes per nje file ose folder ku un jam owner te hedh exception
        if ("file".equalsIgnoreCase(dto.getTargetType())) {
            File file = fileRepository.findById(dto.getTargetId()).orElse(null);
            if (file == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ResponseUtil.error("File nuk u gjet", null));
            }
            if (file.getCreatedBy().getId().equals(kerkuesi.getId())) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(ResponseUtil.error("Nuk mund te beni kerkese per filen" +
                                "ku ju jeni pronar", null));
            }

        } else if ("folder".equalsIgnoreCase(dto.getTargetType())) {
            Folder folder = folderRepository.findById(dto.getTargetId()).orElse(null);
            if (folder == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ResponseUtil.error("Folder nuk u gjet", null));
            }
            if (folder.getCreatedBy().getId().equals(kerkuesi.getId())) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(ResponseUtil.error("Nuk mundoni te beni kerkese per nje folder" +
                                "ku ju jeni pronar", null));
            }

        } else {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ResponseUtil.error("Shkruaj mire tipin (file/folder)", null));
        }

        return null;
    }

    private ResponseEntity<ApiResponse<?>> validateIdAndActionWithUser(Long id, String action , User user) {
        if(id == null || id < 0){
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ResponseUtil.error("Vendos sakte id", id));
        }else if(!(action.equalsIgnoreCase("approve")|| action.equalsIgnoreCase("reject"))){
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ResponseUtil.error("Vendos sakte action , duhet te jete approve ose reject", action));
        }else {
            PermissionRequest kerkesa = requestRepository.findById(id).orElse(null);
            if(kerkesa == null){
               return  ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(ResponseUtil.error("Nuk u gjet kerkese me kete id ", null));
            }
            if(kerkesa.getOwner() == null || !kerkesa.getOwner().getId().equals(user.getId()))
            {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(ResponseUtil.error("Nuk mund ti besh handle nje kerkese ku ti nuk je pronar" +
                                "i ati folderi ose file" , kerkesa));
            }
        }
        return null;

    }

    public boolean hasAccess(User user , Long targetId , String targetType) {

        return requestRepository.existsByDerguesiAndTargetIdAndTargetTypeAndStatus(
                user, targetId, targetType, PermissionRequest.Status.APPROVED
        );
    }

    private User ktheOwnerinEFileOseFolder(PermissionDto dto){
        User owner  ;
        if ("file".equalsIgnoreCase(dto.getTargetType())) {
           owner = fileRepository.findById(dto.getTargetId()).map(File::getCreatedBy).orElse(null);
           return  owner ;
        } else if ("folder".equalsIgnoreCase(dto.getTargetType())) {
           owner = folderRepository.findById(dto.getTargetId()).map(Folder::getCreatedBy).orElse(null);
           return  owner ;
        }
        return null ;
    }



    public void createPermissionRequestsForFolderAndChildren(PermissionDto dto) {
        User kerkuesi = SecurityUtil.getCurrentUser();

        if (kerkuesi == null) {
            throw new RuntimeException("User not authenticated");
        }


        Folder parentFolder = folderRepository.findById(dto.getTargetId())
                .orElseThrow(() -> new RuntimeException("Folder nuk u gjet me kete id"));

    //kerkesa per folderin kryesor duke qene se kam shtuar nje parent request per te gjithe subfolderat ne menyre qe ti marr
        //menjehere kur te bej approve ose reject
        PermissionRequest parentRequest = new PermissionRequest();
        parentRequest.setDerguesi(kerkuesi);
        parentRequest.setTargetId(parentFolder.getId());
        parentRequest.setTargetType("folder");
        parentRequest.setStatus(PermissionRequest.Status.PENDING);
        parentRequest.setCreatedAt(LocalDateTime.now());
        parentRequest.setOwner(parentFolder.getCreatedBy());
        permissionRequestRepository.save(parentRequest);

        //per cdo subfolder te krijoj nje permission se kshu eshte logjika
        List<Folder> subFolders = folderRepository.findAllByPathStartingWith(parentFolder.getPath());
        for (Folder sub : subFolders) {
            if (sub.getId().equals(parentFolder.getId())) continue;

            boolean hasPending = requestRepository.findByDerguesiAndTargetIdAndTargetTypeAndStatus(
                    kerkuesi, sub.getId(), "folder", PermissionRequest.Status.PENDING).isPresent();

            boolean hasApproved = requestRepository.findByDerguesiAndTargetIdAndTargetTypeAndStatus(
                    kerkuesi, sub.getId(), "folder", PermissionRequest.Status.APPROVED).isPresent();

            if (!hasPending && !hasApproved) {
                PermissionRequest req = new PermissionRequest();
                req.setDerguesi(kerkuesi);
                req.setTargetId(sub.getId());
                req.setTargetType("folder");
                req.setStatus(PermissionRequest.Status.PENDING);
                req.setCreatedAt(LocalDateTime.now());
                req.setOwner(sub.getCreatedBy());
                req.setParentRequest(parentRequest);
                permissionRequestRepository.save(req);
            }
        }

        //per cdo file gjithashtu
        List<File> subFiles = fileRepository.findAllByPathStartingWith(parentFolder.getPath());
        for (File file : subFiles) {

            boolean hasPending = requestRepository.findByDerguesiAndTargetIdAndTargetTypeAndStatus(
                    kerkuesi, file.getId(), "file", PermissionRequest.Status.PENDING).isPresent();

            boolean hasApproved = requestRepository.findByDerguesiAndTargetIdAndTargetTypeAndStatus(
                    kerkuesi, file.getId(), "file", PermissionRequest.Status.APPROVED).isPresent();

            if (!hasPending && !hasApproved) {
                PermissionRequest req = new PermissionRequest();
                req.setDerguesi(kerkuesi);
                req.setTargetId(file.getId());
                req.setTargetType("file");
                req.setStatus(PermissionRequest.Status.PENDING);
                req.setCreatedAt(LocalDateTime.now());
                req.setOwner(file.getCreatedBy());
                req.setParentRequest(parentRequest);
                permissionRequestRepository.save(req);
            }
        }
    }

}
