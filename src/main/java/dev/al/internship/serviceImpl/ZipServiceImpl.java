package dev.al.internship.serviceImpl;

import dev.al.internship.service.ZipService;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class ZipServiceImpl implements ZipService {

    //ket metoden e kam gjet te gatshme , ne baeldung zipping and unzipping in java ,,,,,, ta mesoj
    @Override
    //merr 2 param , direktorin qe do behet zip dhe ku do behet zip
    public void zipDirectory(String sourceDirPath, String zipFilePath) {

//        if(Files.exists(Paths.get(zipFilePath).normalize())) {
//            throw new RuntimeException("Zip file me kete emer ekziston");
//        }
        //output stream per me shkru te dhena ne nje file , kur e krijon si objekt shkruan te file
        //qe i kalon si parameter
        try (FileOutputStream fos = new FileOutputStream(zipFilePath);
             //shkruan filet ne formatin zip
             ZipOutputStream zipOut = new ZipOutputStream(fos)) {

            File fileToZip = new File(sourceDirPath);
            zipFile(fileToZip, fileToZip.getName(), zipOut);

        } catch (IOException e) {
            throw new RuntimeException("Zipping deshtoi " + e.getMessage());
        }
    }



    private void zipFile(File fileToZip, String fileName, ZipOutputStream zipOut) throws IOException {
        if (fileToZip.isHidden()) return;

        //nqs eshte direktori qe per raastin tim do jet true fillimisht po jo gjithmone gjate thirrjeve
        //rekursive , kemi zip entry i lllojit direktori dhe i  llojit file . Zip entry perfaqson
        //cdo pjese individuale file apo direktori ne nje ZIP archive .
        if (fileToZip.isDirectory()) {
//nqs filename nuk mbaron me / , shtoja , ruan  filet bosh , pasi pret qe nje direktori te
            //mbaroje me / qe ti thoje zip entry qe eshte direktory dhe jo file
            //put next entry , i thote qe po shtoj nje folder me ate filename ,
            //dhe me pas e mbyll direkt se folderi nuk ka byte data per te lexu
            if (!fileName.endsWith("/")) fileName += "/";
            zipOut.putNextEntry(new ZipEntry(fileName));
            zipOut.closeEntry();
//ideja eshte qe per cdo direktori te marre listen e fileve dhe direktorive dhe t ju beje zip , nqs dir
            //futet prap ne rekursivitet nese file kalon te pjesa e else
            File[] children = fileToZip.listFiles();
            for (File child : children) {
                zipFile(child, fileName + child.getName(), zipOut);
            }
        } else {
//lexo nga file , lexo nga 1 kb , krijo entry per te  , metoda do jete deflated
            try (FileInputStream fis = new FileInputStream(fileToZip)) {
                zipOut.putNextEntry(new ZipEntry(fileName));
                byte[] buffer = new byte[1024];
                int len;
                //kthen numrin e byteve te lexuara , i hedh ne buffer
                while ((len = fis.read(buffer)) >= 0) {
                    //shkruan ne entry , te dhenat nga bufferi
                    zipOut.write(buffer, 0, len);
                }
            }
        }
    }
}
