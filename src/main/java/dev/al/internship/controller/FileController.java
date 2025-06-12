package dev.al.internship.controller;


import dev.al.internship.entity.ApiResponse;
import dev.al.internship.entity.File;
import dev.al.internship.entity.ResponseUtil;
import dev.al.internship.service.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
@RequestMapping("/files")
public class FileController {

    @Autowired
    private final FileService fileService;

    //response entity eshte nje klase qe perfaqson te gjithe http response  , status code , header , body
    //pra perdoret per konfigurimin e http response , eshte generic type
    //nese duam ta perdorim ne endpoint duhet ta kthejme ate

    @PostMapping("/ruajFile")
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

    @PostMapping("/uploadFile")
    public ResponseEntity<ApiResponse<File>> uploadFile(@RequestParam("file") MultipartFile file) {
        try {
            if (file != null && !file.isEmpty()) {
                File fileIUploduar = fileService.uploadFile(file);
                ApiResponse<File> response = ResponseUtil.success("File u ruajt", fileIUploduar, null);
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

    @PostMapping("/renameFile")
    public ResponseEntity<ApiResponse<File>> renameFile( @RequestParam String emriVjeter,
                                                         @RequestParam String emriIRi) {

        try {
            if (emriVjeter != null && !emriVjeter.isEmpty() && emriIRi != null && !emriIRi.isEmpty()) {
                File filePasRename = fileService.renameFile(emriVjeter, emriIRi);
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

    @GetMapping("/downloadFile")
    public ResponseEntity<?> downloadFile(@RequestParam String fileName) {
        try {

            //per momentin funksionon vetem per pdf do  e rreg gjate diteve ne vijm
            byte[] fileContent = fileService.downloadFile(fileName);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);

            //thuaj faqes qe ta shkarkoje skedarin ne kete rast pdf shkarkoje me emrin qe ka
            //pra i thote qe filen hape po trego dhe nje dialog per ta shkarkuar
            headers.setContentDisposition(ContentDisposition
                    .builder("attachment")
                    .filename(fileName)
                    .build());

            return ResponseEntity
                    .ok()
                    .headers(headers)
                    .body(fileContent);

        } catch (RuntimeException e) {
            ApiResponse<File> response = ResponseUtil.error("Gabim gjate shkarkimit " + e.getMessage(), null);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
        }
    }



}
