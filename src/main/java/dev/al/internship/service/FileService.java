package dev.al.internship.service;

import dev.al.internship.entity.File;
import dev.al.internship.entity.Folder;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;

public interface FileService {

    File saveFile(File file);

    File renameFile(Long id , String emriIRi);

   void deleteFile(Long id ) ;


    //perdoret interface MultiPartFile , nje arsye eshte qe duke qene se ne shumicen e rasteve te dhenat
    //ngarkohen si byte , vete nderfaqja e meanxhon ate . e dyta , ka metoda te gatshme , per lexim etj duke
    //perdorur input stream etj , getContentType , getSize . Eshte menyra standarde e dergimit te fileve
    //dhe form datave ne server me http post

    File uploadFile(MultipartFile file);

    File uploadFileToPath(MultipartFile file , String pathiRelativ) ;

    //kthen nje array bytesh
    byte[] downloadFile(Long id);

    //File restoreFileFromBackup(Long id );

    File moveFile(Long id , String destinacioni) ;

     Folder unzipAndSaveAsFolder(String zipFilePath) ;


   //File rollbackToVersion(Long fileId, int versionNumber);
}
