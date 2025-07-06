package dev.al.internship.controller;


import com.fasterxml.jackson.databind.ObjectMapper;
import dev.al.internship.entity.*;
import dev.al.internship.repository.FileRepository;
import dev.al.internship.security.SecurityUtil;
import dev.al.internship.service.FileService;
import dev.al.internship.service.FileVersionService;
import dev.al.internship.serviceImpl.AuditLogServiceImpl;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.SchemaProperty;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/file")
public class FileController {

    @Autowired
    private final FileService fileService;

    @Autowired
    private final FileStorageProperties fileStorageProperties;
    @Autowired
    private FileRepository fileRepository;
    @Autowired
    private AuditLogServiceImpl auditLogServiceImpl;
    @Autowired
    private FileVersionService fileVersionService;

    //response entity eshte nje klase qe perfaqson te gjithe http response  , status code , header , body
    //pra perdoret per konfigurimin e http response , eshte generic type
    //nese duam ta perdorim ne endpoint duhet ta kthejme ate

    @PostMapping("/save")
    @Operation(summary = " Ruan nje file ne databaz jep body nje file  ")
    public ResponseEntity<ApiResponse<File>> ruajFile(@RequestBody File file) {
        if (file.getFilename() != null) {
            File fileIRuajtur = fileService.saveFile(file);
            ApiResponse<File> response = ResponseUtil.success("File u ruajt ", fileIRuajtur, null);
            //201 eshte created
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } else {
            ApiResponse<File> response = ResponseUtil.error("File eshte null ", null);
            //400 eshte  bad request  , client error
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }
    }

    @Operation(summary = " Fshin nje file duke dhene id e file-t  ")
    @PostMapping("/delete")
    public ResponseEntity<ApiResponse<String>> deleteFile(@RequestParam Long id) {
        if(id !=null ) {
            try {
                File file = fileRepository.getById(id);

                fileService.deleteFile(id);

                ApiResponse<String> response = ResponseUtil.success(
                        "File u fshi me sukses",
                        file.getFilename(),
                        //kthen nje single map te pamodifikushem
                        Map.of("Fshire", true)
                );


                return ResponseEntity.status(HttpStatus.OK).body(response);

            } catch (RuntimeException e) {
                e.printStackTrace();
                ApiResponse<String> response = ResponseUtil.error("Gabim gjate fshirjes " + e.getMessage(), null);
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
            }
        }else {
            ApiResponse<String> response = ResponseUtil.error("Emri i filet eshte bosh ose null", null);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }

    }
//ketu te logAudit nuk e kaloj dot multipartfile spse permban input stream qe psh nuk eshte e serailuzeshme , le te kaloj pjese
    //te saja

    @Operation(summary = "Ben upload nje file ne direktorine baze ")
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<File>> uploadFile(@RequestParam MultipartFile file) {
        try {
            if (file != null && !file.isEmpty()) {
                File fileIUploduar = fileService.uploadFile(file);
                ApiResponse<File> response = ResponseUtil.success("File u ruajt", fileIUploduar, null);
              //  logAudit("Upload ne dir baze" , Map.of("file i bere upload " , file )) ;

                return ResponseEntity.status(HttpStatus.CREATED).body(response);

            } else {
                ApiResponse<File> response = ResponseUtil.error("File eshte null ose bosh", null);
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
            }
        } catch (RuntimeException e) {
            ApiResponse<File> response = ResponseUtil.error("Gabim gjate uplodimit " + e.getMessage(), null);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

//kam shtuar metadata sa per demonstrim
    @PostMapping(value = "/uploadToPath", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Ngarko file ne nje path te caktuar")
    public ResponseEntity<ApiResponse<File>> uploadToPath(
            @Parameter(description = "File per te ngarkuar", required = true)
            @RequestParam("file") MultipartFile file,

            @Parameter(description = "Path relativ ku do ruhet file", required = true)
            @RequestParam("path") String relativePath
    ) {


        Map<String, Object> metadata = new HashMap<>();
        metadata.put("timestamp", LocalDateTime.now());
        metadata.put("contentType", file.getContentType() );

        if (file == null || file.isEmpty()) {
            ApiResponse<File> response = ResponseUtil.error("File  bosh ose null", null);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }

        try {
            File uploadedFile = fileService.uploadFileToPath(file, relativePath);
            ApiResponse<File> response = ResponseUtil.success("FFile u ngarkuar ne path  " + relativePath, uploadedFile, metadata);
            return ResponseEntity.status(HttpStatus.CREATED).body(response);

        } catch (RuntimeException e) {
            ApiResponse<File> response = ResponseUtil.error("Gabim gjateuplodimit  " + e.getMessage(), null);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @Operation(summary = "Merr id e filet dhe emrin e ri te filet per ndryshim ")
    @PutMapping("/rename")

    //tek rename file emri vjeter dhe emri i ri duhet te permbajn dhe .typeOfDoc ne vleredhenie psh .pdf . word
    //po e rregullojte service qe vetem emri i vjeter te jepet tamam , emri i ri mund te jepet dhe pa percaktim tipi dokumenti
    public ResponseEntity<ApiResponse<File>> renameFile( @RequestParam Long id ,
                                                         @RequestParam String emriIRi) {

        try {

            if (id != null  && emriIRi != null && !emriIRi.isEmpty()) {
                File filePasRename = fileService.renameFile(id, emriIRi);
                ApiResponse<File> response = ResponseUtil.success("Emri file u ndryshua", filePasRename, null);
                return ResponseEntity.status(HttpStatus.CREATED).body(response);
            }else {
                ApiResponse<File> response = ResponseUtil.error("Emri i ri ose i vjtr e bosh", null);
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
            }

        } catch (RuntimeException e) {
            ApiResponse<File> response = ResponseUtil.error("Gabim gjate rename " + e.getMessage(), null);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }

    }
//by default swaggeri nuk e di qe po kthej binary conent , duhet t ja specitikoj


    @Operation(summary = "Shkarko file nga Id ")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "File u shkarkua me sukses",
                    content = @Content(
                            mediaType = "application/octet-stream",
                            schema = @Schema(type = "string", format = "binary")
                    )
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "File nnuk u gjet")
    })
    @GetMapping(value = "/download", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public ResponseEntity<?> downloadFile(@RequestParam Long id) {
        try {
            File file = fileRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("File me id " + id + " nuk u gjet"));

            Path filePath = Paths.get(file.getPath()).normalize();
            String fileName = filePath.getFileName().toString();

            //per momentin funksionon vetem per pdf do  e rreg gjate diteve ne vijm
            byte[] fileContent = fileService.downloadFile(id);


            String mimeType = Files.probeContentType(filePath);
            if (mimeType == null) {
                mimeType = "application/octet-stream";
            }

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType(mimeType));
            //thuaj faqes qe ta shkarkoje skedarin ne kete rast pdf shkarkoje me emrin qe ka
            //pra i thote qe filen hape po trego dhe nje dialog per ta shkarkuar

            //nese kete .builder attachment e bej inline ateher file dhe do hapet nese suportohet nga browseri dhe do shkarkohet
            //me attachment vetem shkarkohet
            //ne kete rast pdf , jpg qe kam bere prove  do hapet se ajo suportohet nga browseri
            headers.setContentDisposition(ContentDisposition
                            .builder("attachment")
                    //.builder("inline")
                    .filename(fileName)
                    .build());


            return ResponseEntity
                    .ok()
                    .headers(headers)
                    .body(fileContent);

            //me duhet te shttoja IOExecption sepse files.probeContent mund te jape nje excepotion te tille
        } catch (RuntimeException | IOException e) {

            ApiResponse<File> response = ResponseUtil.error("Gabim gjate shkarkimit " + e.getMessage(), null);
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    //nese e heq contentype marr errorin 403 se nuk di si ta serialzioj nje respoonse
                    //ne formatin json pa ja percaktuar
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(response);
        }
    }

    @Operation(summary = " Jep id e filet dhe destinacionin ku do ti besh move  ")
    @PutMapping("/move")
    public ResponseEntity<ApiResponse<File>> moveFile(@RequestParam Long id ,  @RequestParam String destinacioni) {
        try {
            File movedFile = fileService.moveFile(id, destinacioni);
            ApiResponse<File> response = ResponseUtil.success("File u leviz me sukses", movedFile, null);


            return ResponseEntity.status(HttpStatus.OK).body(response);

        } catch (RuntimeException e) {
            ApiResponse<File> response = ResponseUtil.error("File nuk u leviz dot " + e.getMessage(), null);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @PostMapping("/version")
    public ResponseEntity<?> rollbackFile(@RequestParam Long fileId, @RequestParam int versionNumber) {
        try {
            fileVersionService.rollbackToVersion(fileId, versionNumber);
            return ResponseEntity.ok("U be rollback ne versionin: " + versionNumber);
        } catch (RuntimeException e) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body("Gabim gjate rollback: " + e.getMessage());
        } catch (Exception e) {
            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Gabim i panjohur: " + e.getMessage());
        }
    }
    @Operation(summary = "Unzip nje  ZIP file nga nje path ekzistues dhe e ruan si folder ne db")
    @PostMapping("/unzipFromPath")
    public ResponseEntity<ApiResponse<Folder>> unzipFromPath(@RequestParam String zipFilePathString) {
        if (zipFilePathString == null || zipFilePathString.isBlank()) {
            ApiResponse<Folder> response = ResponseUtil.error("Path i ZIP file është bosh ose null", null);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }

        try {
            Path zipPath = Paths.get(fileStorageProperties.getRootPath()).resolve(zipFilePathString).normalize();

            if (!Files.exists(zipPath) || !zipPath.toString().endsWith(".zip")) {
                ApiResponse<Folder> response = ResponseUtil.error("Path nuk ekziston ose nuk është .zip file", null);
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
            }

            Folder extractedFolder = fileService.unzipAndSaveAsFolder(zipFilePathString);

            ApiResponse<Folder> response = ResponseUtil.success(
                    "ZIP file u ekstraktua me sukses",
                    extractedFolder,
                    Map.of("ExtractedTo", extractedFolder.getPath())
            );
            return ResponseEntity.ok(response);

        } catch (RuntimeException e) {
            ApiResponse<Folder> response = ResponseUtil.error("Gabim gjatë unzip ose ruajtjes në DB: " + e.getMessage(), null);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }


}
