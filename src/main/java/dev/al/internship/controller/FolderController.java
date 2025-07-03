package dev.al.internship.controller;

import dev.al.internship.dtos.FileDto;
import dev.al.internship.dtos.FolderDto;
import dev.al.internship.entity.ApiResponse;
import dev.al.internship.entity.Folder;
import dev.al.internship.entity.ResponseUtil;
import dev.al.internship.service.FolderService;
import dev.al.internship.service.FolderVersionService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/folder")
public class FolderController {


    @Autowired
    private FolderService folderService;

    @Autowired
    private  FolderVersionService folderVersionService;


    //e njejta menyre kthimi si te file pak a shume copy paste

    @Operation(summary = "Jep nje path (ose vetem emrin e folderit) dhe do krijohet brenda direktorise baze ")
    @PostMapping("/create")
    public ResponseEntity<ApiResponse<Folder>> createFolder(@RequestParam String path) {
        if (path == null || path.trim().isEmpty()) {
            ApiResponse<Folder> response = ResponseUtil.error("Path jo bosh " , null);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }

        try {
            Folder folder = folderService.createFolder(path);
            ApiResponse<Folder> response = ResponseUtil.success("Folder u krijua me sukses", folder, null);
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (RuntimeException e) {
            ApiResponse<Folder> response = ResponseUtil.error("FOlderi nuk u krijua  " + e.getMessage(), null);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @Operation(summary = "Jep pathin e  folderit qe do besh rename dhe emrin e ri  ")
    @PutMapping("/rename")
    public ResponseEntity<ApiResponse<Folder>> renameFolder(
            @RequestParam String currentPath,
            @RequestParam String newName) {

        if (currentPath == null || currentPath.trim().isEmpty() ||
                newName == null || newName.trim().isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(ResponseUtil.error("Pathet jo bosh", null));
        }

        try {
            Folder folder = folderService.renameFolder(currentPath, newName);
            return ResponseEntity.ok(ResponseUtil.success("Folder u be rename ", folder, null));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ResponseUtil.error("Gabim gajte rename  " + e.getMessage(), null));
        }
    }

    @Operation(summary = "Jep pathin e  folderit qe do fshish  ")
    @DeleteMapping("/delete")
    public ResponseEntity<ApiResponse<Void>> deleteFolder(@RequestParam String path) {
        if (path == null || path.trim().isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(ResponseUtil.error("Path jo bosh ", null));
        }

        try {
            folderService.deleteFolder(path);
            return ResponseEntity.ok(ResponseUtil.success("Folder u fshi me sukses", null, null));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ResponseUtil.error("error gjate fshirjes  " + e.getMessage(), null));
        }
    }

    @Operation(summary = "Jep 2 pathe , pathin e folderit qe do besh move , dhe destinacionin i cili nqs nuk ekzisto do krijohet ")
    @PutMapping("/move")
    public ResponseEntity<ApiResponse<Folder>> moveFolder(
            @RequestParam String currentPath,
            @RequestParam String destinationPath) {

        if (currentPath == null || currentPath.trim().isEmpty() ||
                destinationPath == null || destinationPath.trim().isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(ResponseUtil.error("pathet jo bosh ", null));
        }

        try {
            Folder folder = folderService.moveFolder(currentPath, destinationPath);
            return ResponseEntity.ok(ResponseUtil.success("Folder u leviz me sukses", folder, null));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ResponseUtil.error("Folder nuk u leviz dot " + e.getMessage(), null));
        }
    }
    //e njejta si me filen
    @PostMapping("/version")
    public ResponseEntity<?> rollbackFolder(@RequestParam Long folderId, @RequestParam int versionNumber) {
        try {
            folderVersionService.rollbackToVersion(folderId, versionNumber);
            return ResponseEntity.ok("U be rollback në versionin: " + versionNumber);
            } catch (RuntimeException e) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body("Gabim gjat rollback: " + e.getMessage());
        } catch (Exception e) {
            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Gabim i panjohur: " + e.getMessage());
        }
    }

    @GetMapping("/listoFoldera")
    public ResponseEntity<ApiResponse<List<FolderDto>>> listFolders(@RequestParam Long folderId) {
        if (folderId == null) {
            return ResponseEntity.badRequest()
                    .body(ResponseUtil.error("Folder id nuk mund te jete bosh", null));
        }

        try {
            List<FolderDto> folders = folderService.getFolders(folderId);
            return ResponseEntity.ok(ResponseUtil.success("Folderat u listuan me sukses", folders, null));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ResponseUtil.error("Gabim gjate listimit te folderave " + e.getMessage(), null));
        }
    }

    @GetMapping("/listoFileBrendaFolder")
    public ResponseEntity<ApiResponse<List<FileDto>>> listFile(@RequestParam Long folderId) {
        if (folderId == null) {
            return ResponseEntity.badRequest()
                    .body(ResponseUtil.error("Folder id nuk mund te jete bosh", null));
        }

        try {
            List<FileDto> folders = folderService.getFiles(folderId);
            return ResponseEntity.ok(ResponseUtil.success("Filet u listuan me sukses", folders, null));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ResponseUtil.error("Gabim gjate listimit te fileve " + e.getMessage(), null));
        }
    }
    @PostMapping("/zip")

    public ResponseEntity<ApiResponse<String>> zipFolder(@RequestParam String sourceDirPath) {
        try {

            folderService.ktheFolderNeZip(sourceDirPath);
            ApiResponse<String> response = ResponseUtil.success("Folder u be zip me sukses", null, null);
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (RuntimeException e) {
            ApiResponse<String> errorResponse = ResponseUtil.error("Folder nuk u be dot zip: " + e.getMessage() , null);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }



}
